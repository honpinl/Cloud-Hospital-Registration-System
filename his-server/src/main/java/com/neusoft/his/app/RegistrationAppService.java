package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RegistrationChannel;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.common.enums.SettlementStatus;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.Receipt;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.Schedule;
import com.neusoft.his.domain.Settlement;
import com.neusoft.his.dto.ArriveRegistrationCommand;
import com.neusoft.his.dto.CancelRegistrationCommand;
import com.neusoft.his.dto.CreateSettlementCommand;
import com.neusoft.his.dto.PaySettlementCommand;
import com.neusoft.his.dto.RegisterCommand;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.ReceiptMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.ScheduleMapper;
import com.neusoft.his.mapper.SettlementMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.MaskUtils;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.RegistrationLocationVO;
import com.neusoft.his.vo.RegistrationVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 挂号与退号（FR-03/07/21；BR-01/02/05/11/18）。
 * 占号采用「排班行锁 + 带余号条件的原子扣减」；退号释放号源且只释放一次。
 * 窗口有费挂号生成 WAIT_PAY 待收费单；窗口免费号直接待诊；线上预约只占号（RESERVED），不生成任何线上应付款。
 */
@Service
public class RegistrationAppService {

    private final RegistrationMapper registrationMapper;
    private final ScheduleMapper scheduleMapper;
    private final SettlementMapper settlementMapper;
    private final ReceiptMapper receiptMapper;
    private final PatientMapper patientMapper;
    private final NoGenerator noGenerator;
    private final BusinessLogService businessLogService;
    private final SettlementAppService settlementAppService;
    private final SimulatedNotificationService notificationService;
    private final P1bAppService p1bAppService;

    public RegistrationAppService(RegistrationMapper registrationMapper, ScheduleMapper scheduleMapper,
                                  SettlementMapper settlementMapper,
                                  ReceiptMapper receiptMapper, PatientMapper patientMapper, NoGenerator noGenerator,
                                  BusinessLogService businessLogService, SettlementAppService settlementAppService,
                                  SimulatedNotificationService notificationService, P1bAppService p1bAppService) {
        this.registrationMapper = registrationMapper;
        this.scheduleMapper = scheduleMapper;
        this.settlementMapper = settlementMapper;
        this.receiptMapper = receiptMapper;
        this.patientMapper = patientMapper;
        this.noGenerator = noGenerator;
        this.businessLogService = businessLogService;
        this.settlementAppService = settlementAppService;
        this.notificationService = notificationService;
        this.p1bAppService = p1bAppService;
    }

    // ------------------------------------------------------------------ register

    @Transactional
    public RegistrationVO registerStaff(RegisterCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        return doRegister(command, RegistrationChannel.WINDOW, OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), null);
    }

    @Transactional
    public RegistrationVO registerPublic(RegisterCommand command) {
        AuthPrincipal operator = AuthContext.requirePublic();
        return doRegister(command, RegistrationChannel.PUBLIC_SELF_SERVICE, OperatorType.PATIENT,
                operator.getId(), operator.getDisplayName(), operator.getId());
    }

    private RegistrationVO doRegister(RegisterCommand command, RegistrationChannel channel, OperatorType operatorType,
                                      Long operatorId, String operatorName, Long publicAccountId) {
        if (command == null || command.patientId() == null || command.scheduleId() == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        LocalDateTime now = LocalDateTime.now();

        // 行锁串行化同一排班的占号，保证排队号唯一、余号不超卖（NFR-01）
        Schedule schedule = scheduleMapper.selectByIdForUpdate(command.scheduleId());
        if (schedule == null) {
            throw BusinessException.badRequest("schedule.notFound");
        }
        if (!Boolean.TRUE.equals(schedule.getEnabled())) {
            throw BusinessException.badRequest("schedule.disabled");
        }
        if (schedule.getWorkDate().isBefore(now.toLocalDate())) {
            throw BusinessException.badRequest("schedule.datePast");
        }
        Patient patient = patientMapper.selectById(command.patientId());
        if (patient == null) {
            throw BusinessException.badRequest("patient.notFound");
        }
        if (channel == RegistrationChannel.PUBLIC_SELF_SERVICE) {
            if (patient.getPatientAccountId() == null || !patient.getPatientAccountId().equals(publicAccountId)) {
                throw BusinessException.forbidden("patient.notOwned");
            }
        }
        if (schedule.getRemainingSlots() == null || schedule.getRemainingSlots() <= 0) {
            throw BusinessException.badRequest("schedule.slotsExhausted");
        }
        // P1-B：线上过线信誉先校验；预约与窗口均按实际就诊人检查同日有效挂号，须用户确认后才继续。
        p1bAppService.assertBookingAllowed(patient.getId(), schedule.getId(), Boolean.TRUE.equals(command.confirmDuplicate()),
                channel == RegistrationChannel.PUBLIC_SELF_SERVICE);
        int updated = scheduleMapper.decrementSlot(schedule.getId());
        if (updated != 1) {
            throw BusinessException.badRequest("schedule.slotsExhausted");
        }
        Integer maxQueue = registrationMapper.selectMaxQueueNo(schedule.getId());
        int nextQueue = (maxQueue == null ? 0 : maxQueue) + 1;
        String queueNo = String.format("%03d", nextQueue);

        BigDecimal fee = schedule.getRegistrationFee() == null ? BigDecimal.ZERO : schedule.getRegistrationFee();
        Registration registration = new Registration();
        registration.setRegistrationNo(noGenerator.nextRegistrationNo());
        registration.setPatientId(patient.getId());
        registration.setScheduleId(schedule.getId());
        registration.setDepartmentId(schedule.getDepartmentId());
        registration.setDoctorId(schedule.getDoctorId());
        registration.setChannel(channel);
        registration.setQueueNo(queueNo);
        registration.setStatus(Registration.initialStatus(channel, fee));
        registration.setRegistrationFee(fee);
        registration.setLanguage(command.language() == null || command.language().isBlank() ? "zh-CN" : command.language().trim());
        registration.setQueueVoided(false);
        registration.setCreatedAt(now);
        registration.setUpdatedAt(now);
        registrationMapper.insert(registration);

        businessLogService.log(BusinessObjectType.REGISTRATION, registration.getId(), "CREATE", null,
                registration.getStatus().name(), operatorType, operatorId, operatorName, patient.getId(),
                registration.getId(), fee, null,
                "channel=" + channel.name() + ",queueNo=" + queueNo + ",scheduleId=" + schedule.getId());

        if (channel == RegistrationChannel.WINDOW && registration.hasFee()) {
            createRegistrationFeeSettlement(registration, now, operatorType, operatorId, operatorName);
        }
        // P1-A：业务记录写入成功后保存教学模拟短信（不接真实网关；不是真实送达）。
        // 重新读取带科室/医生/排班日期的联表对象，保证通知模板使用真实业务节点而不是空显示字段。
        Registration enriched = registrationMapper.selectById(registration.getId());
        notificationService.registrationCreated(enriched, schedule, patient, now);
        return toVO(enriched);
    }

    /** 窗口有费挂号/线上预约到院缴费时通过统一入口生成唯一挂号费待收费单（BR-03：每来源至多一张）。 */
    private Settlement createRegistrationFeeSettlement(Registration registration, LocalDateTime now,
                                                       OperatorType operatorType, Long operatorId, String operatorName) {
        Schedule schedule = scheduleMapper.selectById(registration.getScheduleId());
        String deptName = schedule == null ? "" : schedule.getDepartmentNameZh();
        String doctorName = schedule == null ? "" : schedule.getDoctorNameZh();
        BigDecimal fee = registration.getRegistrationFee();
        CreateSettlementCommand command = new CreateSettlementCommand(
                SettlementSourceType.REGISTRATION_FEE, registration.getId(), registration.getId(), fee,
                List.of(new CreateSettlementCommand.ChargeItemCommand(
                        SettlementSourceType.REGISTRATION_FEE.name(),
                        "挂号费（" + deptName + "·" + doctorName + "）", fee, 1)));
        return settlementAppService.createPendingSettlement(command, operatorType, operatorId, operatorName);
    }

    // ------------------------------------------------------------------ arrival (online reservation -> on-site payment / confirmation)

    @Transactional
    public RegistrationVO arrive(Long registrationId, ArriveRegistrationCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        LocalDateTime now = LocalDateTime.now();
        Registration registration = registrationMapper.selectByIdForUpdate(registrationId);
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (registration.getStatus() != RegistrationStatus.RESERVED) {
            throw BusinessException.badRequest("registration.arrive.invalidStatus", registration.getStatus());
        }
        if (registration.hasFee()) {
            if (command == null || command.paymentMethod() == null) {
                throw BusinessException.badRequest("settlement.paymentMethod.required");
            }
            Settlement settlement = createRegistrationFeeSettlement(registration, now, OperatorType.STAFF,
                    operator.getId(), operator.getDisplayName());
            // 与窗口挂号费收费共用同一收费用例，保证收据、状态迁移、日志与幂等规则一致
            settlementAppService.pay(settlement.getId(),
            new PaySettlementCommand(command.paymentMethod(), command.changeReason(), null, command.demoMedicalCardToken()));
        } else {
            registration.confirmArrival(now);
            registrationMapper.update(registration);
            businessLogService.log(BusinessObjectType.REGISTRATION, registration.getId(), "ARRIVE",
                    RegistrationStatus.RESERVED.name(), RegistrationStatus.WAIT_CONSULTATION.name(),
                    OperatorType.STAFF, operator.getId(), operator.getDisplayName(), registration.getPatientId(),
                    registration.getId(), null, null, "免费号到院确认");
        }
        return toVO(registrationMapper.selectById(registrationId));
    }

    // ------------------------------------------------------------------ cancel

    @Transactional
    public RegistrationVO cancelStaff(Long registrationId, CancelRegistrationCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        return doCancel(registrationId, command == null ? null : command.reason(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), null);
    }

    @Transactional
    public RegistrationVO cancelPublic(Long registrationId, CancelRegistrationCommand command) {
        AuthPrincipal operator = AuthContext.requirePublic();
        return doCancel(registrationId, command == null ? null : command.reason(), OperatorType.PATIENT,
                operator.getId(), operator.getDisplayName(), operator.getId());
    }

    private RegistrationVO doCancel(Long registrationId, String reason, OperatorType operatorType,
                                    Long operatorId, String operatorName, Long publicAccountId) {
        LocalDateTime now = LocalDateTime.now();
        Registration registration = registrationMapper.selectByIdForUpdate(registrationId);
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (publicAccountId != null) {
            Patient patient = patientMapper.selectById(registration.getPatientId());
            if (patient == null || patient.getPatientAccountId() == null
                    || !patient.getPatientAccountId().equals(publicAccountId)) {
                throw BusinessException.forbidden("registration.notOwned");
            }
        }
        Schedule schedule = scheduleMapper.selectById(registration.getScheduleId());
        if (schedule == null) {
            throw BusinessException.badRequest("schedule.notFound");
        }
        RegistrationStatus fromStatus = registration.getStatus();
        registration.cancel(schedule.getWorkDate(), now);

        int released = scheduleMapper.incrementSlot(registration.getScheduleId());
        if (released != 1) {
            throw BusinessException.conflict("schedule.releaseFailed");
        }
        registrationMapper.update(registration);

        Settlement feeSettlement = settlementMapper.selectBySource(SettlementSourceType.REGISTRATION_FEE.name(), registration.getId());
        if (feeSettlement != null && feeSettlement.getStatus() == SettlementStatus.PAID) {
            String refundReason = reason == null || reason.isBlank() ? "退号退费" : reason.trim();
            feeSettlement.refund(refundReason, operatorId, now);
            settlementMapper.update(feeSettlement);
            businessLogService.log(BusinessObjectType.SETTLEMENT, feeSettlement.getId(), "REFUND",
                    SettlementStatus.PAID.name(), SettlementStatus.REFUNDED.name(), operatorType, operatorId,
                    operatorName, registration.getPatientId(), registration.getId(), feeSettlement.getRefundedAmount(),
                    refundReason, "退号联动退挂号费，method=" + feeSettlement.getPaymentMethod());
            notificationService.refundAccepted(feeSettlement, registration.getPatientId(), now);
        }
        businessLogService.log(BusinessObjectType.REGISTRATION, registration.getId(), "CANCEL",
                fromStatus.name(), RegistrationStatus.CANCELLED.name(), operatorType, operatorId, operatorName,
                registration.getPatientId(), registration.getId(), registration.getRegistrationFee(),
                reason == null || reason.isBlank() ? null : reason.trim(), "释放号源 1 个，原排队号作废");
        Registration enriched = registrationMapper.selectById(registrationId);
        notificationService.registrationCancelled(enriched == null ? registration : enriched, now);
        return toVO(enriched == null ? registration : enriched);
    }

    // ------------------------------------------------------------------ queries

    public List<RegistrationVO> listStaff(String status, String channel, String keyword, Long patientId) {
        return registrationMapper.list(patientId, null, trimToNull(status), trimToNull(channel), trimToNull(keyword))
                .stream().map(this::toVO).toList();
    }

    public List<RegistrationVO> listPublic(String status) {
        AuthPrincipal principal = AuthContext.requirePublic();
        return registrationMapper.list(null, principal.getId(), trimToNull(status), null, null)
                .stream().map(this::toVO).toList();
    }

    public RegistrationVO getStaff(Long id) {
        return toVO(requireRegistration(id));
    }

    public RegistrationVO getPublic(Long id) {
        AuthPrincipal principal = AuthContext.requirePublic();
        Registration registration = requireRegistration(id);
        Patient patient = patientMapper.selectById(registration.getPatientId());
        if (patient == null || patient.getPatientAccountId() == null
                || !patient.getPatientAccountId().equals(principal.getId())) {
            throw BusinessException.forbidden("registration.notOwned");
        }
        return toVO(registration);
    }

    private Registration requireRegistration(Long id) {
        Registration registration = registrationMapper.selectById(id);
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        return registration;
    }

    public RegistrationVO toVO(Registration r) {
        LocalDateTime now = LocalDateTime.now();
        boolean canCancel = false;
        String cancellableUntil = null;
        long cancelRemainingSeconds = 0L;
        String cancelRuleCode = "NOT_CANCELLABLE";
        if (r.getScheduleWorkDate() != null && r.getCreatedAt() != null) {
            LocalDateTime beforeWorkDate = r.getScheduleWorkDate().atStartOfDay().minusSeconds(1);
            LocalDateTime withinFiveMinutes = r.getCreatedAt().plusMinutes(Registration.CANCEL_WINDOW_MINUTES);
            LocalDateTime deadline = beforeWorkDate.isAfter(withinFiveMinutes) ? beforeWorkDate : withinFiveMinutes;
            cancellableUntil = DateFormats.format(deadline);
            canCancel = r.canCancel(r.getScheduleWorkDate(), now);
            if (canCancel) {
                cancelRemainingSeconds = Math.max(0L, Duration.between(now, deadline).getSeconds());
                cancelRuleCode = now.toLocalDate().isBefore(r.getScheduleWorkDate())
                        ? "BEFORE_VISIT_DAY" : "SAME_DAY_FIVE_MINUTES";
            }
        }
        Settlement feeSettlement = settlementMapper.selectBySource(SettlementSourceType.REGISTRATION_FEE.name(), r.getId());
        String receiptNo = null;
        if (feeSettlement != null) {
            for (Receipt receipt : receiptMapper.listBySettlementId(feeSettlement.getId())) {
                if ("PAPER".equals(receipt.getReceiptType())) {
                    receiptNo = receipt.getReceiptNo();
                }
            }
        }
        String pickupAt = null, pickupChannel = null, checkinAt = null, checkinChannel = null;
        for (P1bAppService.AttendanceVO attendance : p1bAppService.listAttendance(r.getId())) {
            if ("PICKUP".equals(attendance.actionType())) { pickupAt = attendance.occurredAt(); pickupChannel = attendance.channel(); }
            if ("CHECKIN".equals(attendance.actionType())) { checkinAt = attendance.occurredAt(); checkinChannel = attendance.channel(); }
        }
        RegistrationLocationVO location = null;
        if (r.getRealHospitalId() != null) {
            location = new RegistrationLocationVO(
                    r.getRealHospitalId(), r.getRealHospitalNameZh(), r.getRealHospitalNameEn(),
                    r.getRealHospitalAddressZh(), r.getRealHospitalAddressEn(), r.getRealHospitalPhone(),
                    r.getRealHospitalLongitude(), r.getRealHospitalLatitude(),
                    r.getRealDepartmentId(), r.getRealDepartmentNameZh(), r.getRealDepartmentNameEn(),
                    Boolean.TRUE.equals(r.getRealDepartmentLocationPublished()),
                    r.getRealDepartmentBuildingZh(), r.getRealDepartmentBuildingEn(),
                    r.getRealDepartmentFloorZh(), r.getRealDepartmentFloorEn(),
                    r.getRealDepartmentAreaZh(), r.getRealDepartmentAreaEn(),
                    r.getRealDepartmentLocationNoteZh(), r.getRealDepartmentLocationNoteEn(),
                    r.getRealDepartmentSourceUrl(),
                    r.getRealDepartmentVerifiedAt() == null ? null : DateFormats.format(r.getRealDepartmentVerifiedAt()));
        }
        return new RegistrationVO(
                r.getId(), r.getRegistrationNo(), r.getPatientId(), r.getPatientName(),
                MaskUtils.maskDocumentNo(r.getPatientDocumentNo()), MaskUtils.maskPhone(r.getPatientPhone()),
                r.getScheduleId(), r.getDepartmentId(), r.getDepartmentNameZh(), r.getDepartmentNameEn(),
                r.getDoctorId(), r.getDoctorNameZh(), r.getDoctorNameEn(),
                DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(),
                r.getChannel() == null ? null : r.getChannel().name(), r.getQueueNo(), r.isQueueVoided(),
                r.getStatus() == null ? null : r.getStatus().name(), r.getRegistrationFee(), r.getLanguage(),
                DateFormats.format(r.getPaidAt()), DateFormats.format(r.getCancelledAt()), DateFormats.format(r.getCreatedAt()),
                canCancel, cancellableUntil,
                feeSettlement == null ? null : feeSettlement.getId(),
                feeSettlement == null || feeSettlement.getStatus() == null ? null : feeSettlement.getStatus().name(),
                feeSettlement == null || feeSettlement.getSelectedPaymentMethod() == null ? null : feeSettlement.getSelectedPaymentMethod().name(),
                feeSettlement == null || feeSettlement.getPaymentMethod() == null ? null : feeSettlement.getPaymentMethod().name(),
                receiptNo, cancelRemainingSeconds, cancelRuleCode,
                pickupAt, pickupChannel, checkinAt, checkinChannel,
                p1bAppService.isNoShow(r.getId()), p1bAppService.hasReplacement(r.getId()),
                r.getRealHospitalId(), r.getRealDepartmentId(), r.getRealHospitalNameZh(), r.getRealHospitalNameEn(),
                location);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
