package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.domain.Drug;
import com.neusoft.his.domain.Prescription;
import com.neusoft.his.domain.PrescriptionItem;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.Settlement;
import com.neusoft.his.dto.CreatePrescriptionsCommand;
import com.neusoft.his.dto.CreatePrescriptionsCommand.PrescriptionDraft;
import com.neusoft.his.dto.CreatePrescriptionsCommand.PrescriptionItemDraft;
import com.neusoft.his.dto.CreateSettlementCommand;
import com.neusoft.his.dto.VoidPrescriptionCommand;
import com.neusoft.his.mapper.DrugMapper;
import com.neusoft.his.mapper.PrescriptionItemMapper;
import com.neusoft.his.mapper.PrescriptionMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.SettlementMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.DrugVO;
import com.neusoft.his.vo.PrescriptionItemVO;
import com.neusoft.his.vo.PrescriptionVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 门诊处方开立、查询与作废（FR-30/BR-18；WF-CLIN-04、WF-RX-01）。 */
@Service
public class PrescriptionAppService {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999.99");
    private static final int MAX_USAGE_TEXT_LENGTH = 100;

    private final RegistrationMapper registrationMapper;
    private final PrescriptionMapper prescriptionMapper;
    private final PrescriptionItemMapper prescriptionItemMapper;
    private final DrugMapper drugMapper;
    private final SettlementMapper settlementMapper;
    private final SettlementAppService settlementAppService;
    private final NoGenerator noGenerator;
    private final BusinessLogService businessLogService;

    public PrescriptionAppService(RegistrationMapper registrationMapper, PrescriptionMapper prescriptionMapper,
                                  PrescriptionItemMapper prescriptionItemMapper, DrugMapper drugMapper,
                                  SettlementMapper settlementMapper, SettlementAppService settlementAppService,
                                  NoGenerator noGenerator, BusinessLogService businessLogService) {
        this.registrationMapper = registrationMapper;
        this.prescriptionMapper = prescriptionMapper;
        this.prescriptionItemMapper = prescriptionItemMapper;
        this.drugMapper = drugMapper;
        this.settlementMapper = settlementMapper;
        this.settlementAppService = settlementAppService;
        this.noGenerator = noGenerator;
        this.businessLogService = businessLogService;
    }

    /** 医生开方时只读启用药品目录，不写库存、不占用库存。 */
    public List<DrugVO> listEnabledDrugs() {
        requireOutpatientDoctor();
        return drugMapper.listEnabled().stream().map(PrescriptionAppService::toDrugVO).toList();
    }

    /** 查询本人接诊/已完成诊次的全部处方，所选支付方式与实付方式分别只读返回。 */
    public List<PrescriptionVO> listPrescriptions(Long registrationId) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        if (registrationId == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        Registration registration = registrationMapper.selectById(registrationId);
        requireOwnedConsultation(registration, doctor);
        return prescriptionMapper.listByRegistrationId(registrationId).stream()
                .map(p -> toPrescriptionVO(p, registration, doctor))
                .toList();
    }

    @Transactional
    public List<PrescriptionVO> createPrescriptions(CreatePrescriptionsCommand command) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        if (command == null || command.registrationId() == null
                || command.prescriptions() == null || command.prescriptions().isEmpty()) {
            throw BusinessException.badRequest("prescription.create.invalidCommand");
        }
        LocalDateTime now = LocalDateTime.now();
        Registration registration = registrationMapper.selectByIdForUpdate(command.registrationId());
        requireOwnedConsultationForUpdate(registration, doctor);
        List<PrescriptionVO> result = new ArrayList<>();
        for (PrescriptionDraft draft : command.prescriptions()) {
            result.add(createOnePrescription(registration, doctor, draft, now));
        }
        return result;
    }

    @Transactional
    public PrescriptionVO voidUnpaid(VoidPrescriptionCommand command) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        if (command == null || command.prescriptionId() == null) {
            throw BusinessException.badRequest("prescription.create.invalidCommand");
        }
        Prescription snapshot = prescriptionMapper.selectById(command.prescriptionId());
        if (snapshot == null) {
            throw BusinessException.badRequest("prescription.notFound");
        }
        // Lock order: registration -> prescription -> settlement (via fee service).
        Registration registration = registrationMapper.selectByIdForUpdate(snapshot.getRegistrationId());
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (!doctor.getId().equals(registration.getDoctorId())) {
            throw BusinessException.forbidden("outpatient.visit.notOwned");
        }
        if (registration.getStatus() != RegistrationStatus.IN_CONSULTATION) {
            throw BusinessException.badRequest("prescription.void.visitNotInConsultation", registration.getStatus());
        }
        Prescription prescription = prescriptionMapper.selectByIdForUpdate(command.prescriptionId());
        if (prescription == null) {
            throw BusinessException.badRequest("prescription.notFound");
        }
        String fromStatus = prescription.getStatus() == null ? null : prescription.getStatus().name();
        LocalDateTime now = LocalDateTime.now();
        prescription.voidUnpaid(doctor.getId(), now);
        prescriptionMapper.update(prescription);
        // A2：作废未缴费处方时同步关闭待审记录，避免药师工作台残留无法处理的 PENDING。
        prescriptionMapper.cancelPendingReviews(prescription.getId());
        String reason = trimToNull(command.reason());
        businessLogService.log(BusinessObjectType.PRESCRIPTION, prescription.getId(), "VOID_UNPAID",
                fromStatus, prescription.getStatus().name(), OperatorType.STAFF, doctor.getId(),
                doctor.getDisplayName(), registration.getPatientId(), registration.getId(),
                prescription.getTotalAmount(), reason,
                "prescriptionNo=" + prescription.getPrescriptionNo() + ",doctorId=" + doctor.getId());
        settlementAppService.cancelPendingByVoidedSource(SettlementSourceType.PRESCRIPTION,
                prescription.getId(), reason, OperatorType.STAFF, doctor.getId(), doctor.getDisplayName());
        return toPrescriptionVO(prescription, registration, doctor);
    }

    private PrescriptionVO createOnePrescription(Registration registration, AuthPrincipal doctor,
                                                 PrescriptionDraft draft, LocalDateTime now) {
        if (draft == null || draft.selectedPaymentMethod() == null) {
            throw BusinessException.badRequest("prescription.paymentMethod.required");
        }
        PaymentMethod selectedPaymentMethod = draft.selectedPaymentMethod();
            if (!selectedPaymentMethod.isAvailableNow()) {
            throw BusinessException.badRequest("prescription.paymentMethod.unsupported");
        }
        if (draft.items() == null || draft.items().isEmpty()) {
            throw BusinessException.badRequest("prescription.items.empty");
        }

        List<PrescriptionItem> items = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (PrescriptionItemDraft itemDraft : draft.items()) {
            if (itemDraft == null || itemDraft.drugId() == null) {
                throw BusinessException.badRequest("prescription.item.invalid");
            }
            if (itemDraft.quantity() == null || itemDraft.quantity() <= 0) {
                throw BusinessException.badRequest("prescription.quantity.invalid");
            }
            if (itemDraft.days() == null || itemDraft.days() <= 0) {
                throw BusinessException.badRequest("prescription.days.invalid");
            }
            String usageMethod = trimToNull(itemDraft.usageMethod());
            String dosage = trimToNull(itemDraft.dosage());
            String frequency = trimToNull(itemDraft.frequency());
            if (usageMethod == null || dosage == null || frequency == null) {
                throw BusinessException.badRequest("prescription.usage.required");
            }
            if (usageMethod.length() > MAX_USAGE_TEXT_LENGTH || dosage.length() > MAX_USAGE_TEXT_LENGTH
                    || frequency.length() > MAX_USAGE_TEXT_LENGTH) {
                throw BusinessException.badRequest("prescription.usage.tooLong");
            }
            Drug drug = drugMapper.selectById(itemDraft.drugId());
            if (drug == null || !Boolean.TRUE.equals(drug.getEnabled())
                    || drug.getUnitPrice() == null || drug.getUnitPrice().signum() < 0) {
                throw BusinessException.badRequest("prescription.drug.unavailable");
            }
            BigDecimal itemAmount = drug.getUnitPrice()
                    .multiply(BigDecimal.valueOf(itemDraft.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(itemAmount);
            if (totalAmount.compareTo(MAX_AMOUNT) > 0) {
                throw BusinessException.badRequest("prescription.amount.outOfRange");
            }
            PrescriptionItem item = new PrescriptionItem();
            item.setDrugId(drug.getId());
            item.setDrugNameSnapshot(drug.getNameZh());
            item.setSpecSnapshot(drug.getSpec());
            item.setUnitPriceSnapshot(drug.getUnitPrice().setScale(2, RoundingMode.HALF_UP));
            item.setQuantity(itemDraft.quantity());
            item.setUsageMethod(usageMethod);
            item.setDosage(dosage);
            item.setFrequency(frequency);
            item.setDays(itemDraft.days());
            item.setAmount(itemAmount);
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            items.add(item);
        }

        Prescription prescription = new Prescription();
        prescription.setPrescriptionNo(noGenerator.nextPrescriptionNo());
        prescription.setRegistrationId(registration.getId());
        prescription.setDoctorId(doctor.getId());
        prescription.setStatus(PrescriptionStatus.WAIT_PAY);
        prescription.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        prescription.setSelectedPaymentMethod(selectedPaymentMethod);
        prescription.setSelectedBy(doctor.getId());
        prescription.setSelectedAt(now);
        prescription.setCreatedAt(now);
        prescription.setUpdatedAt(now);
        prescriptionMapper.insert(prescription);
        // A2：新处方在同一事务内进入待药师审方v1；历史种子无审方记录按兼容放行。
        prescriptionMapper.insertPendingReview(prescription.getId(), doctor.getId(), now);

        List<CreateSettlementCommand.ChargeItemCommand> chargeItems = new ArrayList<>();
        for (PrescriptionItem item : items) {
            item.setPrescriptionId(prescription.getId());
            prescriptionItemMapper.insert(item);
            chargeItems.add(new CreateSettlementCommand.ChargeItemCommand(
                    SettlementSourceType.PRESCRIPTION.name(), item.getDrugNameSnapshot(),
                    item.getUnitPriceSnapshot(), item.getQuantity()));
        }
        businessLogService.log(BusinessObjectType.PRESCRIPTION, prescription.getId(), "CREATE",
                null, PrescriptionStatus.WAIT_PAY.name(), OperatorType.STAFF, doctor.getId(),
                doctor.getDisplayName(), registration.getPatientId(), registration.getId(),
                prescription.getTotalAmount(), null,
                "prescriptionNo=" + prescription.getPrescriptionNo()
                        + ",selectedPaymentMethod=" + selectedPaymentMethod.name()
                        + ",doctorId=" + doctor.getId());

        // 同一事务内由收费域统一创建唯一待收费单与收费明细；失败则处方、明细、日志全部回滚。
        CreateSettlementCommand settlementCommand = new CreateSettlementCommand(
                SettlementSourceType.PRESCRIPTION, prescription.getId(), registration.getId(),
                prescription.getTotalAmount(), chargeItems);
        settlementAppService.createPendingSettlement(settlementCommand, OperatorType.STAFF,
                doctor.getId(), doctor.getDisplayName());
        return toPrescriptionVO(prescription, registration, doctor);
    }

    private AuthPrincipal requireOutpatientDoctor() {
        AuthPrincipal principal = AuthContext.requireStaff();
        if (!principal.hasRole(RoleCode.OUTPATIENT_DOCTOR)) {
            throw BusinessException.forbidden("outpatient.doctor.required");
        }
        return principal;
    }

    private static void requireOwnedConsultation(Registration registration, AuthPrincipal doctor) {
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (!doctor.getId().equals(registration.getDoctorId())) {
            throw BusinessException.forbidden("outpatient.visit.notOwned");
        }
        if (registration.getStatus() != RegistrationStatus.IN_CONSULTATION
                && registration.getStatus() != RegistrationStatus.COMPLETED) {
            throw BusinessException.badRequest("outpatient.visit.notInConsultation", registration.getStatus());
        }
    }

    private static void requireOwnedConsultationForUpdate(Registration registration, AuthPrincipal doctor) {
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (!doctor.getId().equals(registration.getDoctorId())) {
            throw BusinessException.forbidden("outpatient.visit.notOwned");
        }
        if (registration.getStatus() != RegistrationStatus.IN_CONSULTATION) {
            throw BusinessException.badRequest("outpatient.visit.notInConsultation", registration.getStatus());
        }
    }

    private PrescriptionVO toPrescriptionVO(Prescription prescription, Registration registration, AuthPrincipal viewer) {
        List<PrescriptionItemVO> items = prescriptionItemMapper.listByPrescriptionId(prescription.getId()).stream()
                .map(PrescriptionAppService::toPrescriptionItemVO).toList();
        Settlement settlement = settlementMapper.selectBySource(
                SettlementSourceType.PRESCRIPTION.name(), prescription.getId());
        String actualPaymentMethod = settlement == null || settlement.getPaymentMethod() == null
                ? null : settlement.getPaymentMethod().name();
        String changedReason = settlement == null ? null : settlement.getPaymentMethodChangedReason();
        boolean canVoid = registration.getStatus() == RegistrationStatus.IN_CONSULTATION
                && viewer.getId().equals(prescription.getDoctorId())
                && prescription.getStatus() == PrescriptionStatus.WAIT_PAY;
        PrescriptionVO vo = new PrescriptionVO();
        vo.setId(prescription.getId());
        vo.setPrescriptionNo(prescription.getPrescriptionNo());
        vo.setRegistrationId(prescription.getRegistrationId());
        vo.setRegistrationNo(registration.getRegistrationNo());
        vo.setPatientId(registration.getPatientId());
        vo.setPatientName(registration.getPatientName());
        vo.setPatientNo(registration.getPatientNo());
        vo.setDoctorId(prescription.getDoctorId());
        vo.setDoctorName(registration.getDoctorNameZh());
        vo.setStatus(prescription.getStatus() == null ? null : prescription.getStatus().name());
        vo.setTotalAmount(prescription.getTotalAmount());
        vo.setSelectedPaymentMethod(prescription.getSelectedPaymentMethod() == null
                ? null : prescription.getSelectedPaymentMethod().name());
        vo.setPaymentMethod(actualPaymentMethod);
        vo.setActualPaymentMethod(actualPaymentMethod);
        vo.setPaymentMethodChangedReason(changedReason);
        vo.setCreatedAt(DateFormats.format(prescription.getCreatedAt()));
        vo.setDispensedAt(DateFormats.format(prescription.getDispensedAt()));
        vo.setUpdatedAt(DateFormats.format(prescription.getUpdatedAt()));
        vo.setCanVoid(canVoid);
        vo.setItems(items);
        return vo;
    }

    private static PrescriptionItemVO toPrescriptionItemVO(PrescriptionItem item) {
        PrescriptionItemVO vo = new PrescriptionItemVO();
        vo.setId(item.getId());
        vo.setPrescriptionId(item.getPrescriptionId());
        vo.setDrugId(item.getDrugId());
        vo.setDrugNameSnapshot(item.getDrugNameSnapshot());
        vo.setSpecSnapshot(item.getSpecSnapshot());
        vo.setUnitPriceSnapshot(item.getUnitPriceSnapshot());
        vo.setQuantity(item.getQuantity());
        vo.setUsageMethod(item.getUsageMethod());
        vo.setDosage(item.getDosage());
        vo.setFrequency(item.getFrequency());
        vo.setDays(item.getDays());
        vo.setAmount(item.getAmount());
        return vo;
    }

    private static DrugVO toDrugVO(Drug drug) {
        DrugVO vo = new DrugVO();
        vo.setId(drug.getId());
        vo.setDrugCode(drug.getDrugCode());
        vo.setNameZh(drug.getNameZh());
        vo.setNameEn(drug.getNameEn());
        vo.setSpec(drug.getSpec());
        vo.setUnit(drug.getUnit());
        vo.setUnitPrice(drug.getUnitPrice());
        vo.setStockQuantity(drug.getStockQuantity());
        vo.setEnabled(Boolean.TRUE.equals(drug.getEnabled()));
        vo.setLowStock(drug.getStockQuantity() != null && drug.getStockQuantity() <= 2);
        vo.setUpdatedAt(DateFormats.format(drug.getUpdatedAt()));
        return vo;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
