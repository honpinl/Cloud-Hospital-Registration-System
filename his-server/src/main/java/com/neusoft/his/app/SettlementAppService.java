package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.ReturnOrderStatus;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.common.enums.SettlementStatus;
import com.neusoft.his.common.enums.TechOrderStatus;
import com.neusoft.his.domain.ChargeItem;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.PatientAccount;
import com.neusoft.his.domain.Prescription;
import com.neusoft.his.domain.Receipt;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.ReturnOrder;
import com.neusoft.his.domain.Settlement;
import com.neusoft.his.domain.TechOrder;
import com.neusoft.his.dto.CancelSettlementCommand;
import com.neusoft.his.dto.CreateSettlementCommand;
import com.neusoft.his.dto.PaySettlementCommand;
import com.neusoft.his.dto.RefundReturnOrderCommand;
import com.neusoft.his.dto.RefundSettlementCommand;
import com.neusoft.his.dto.SendEmailReceiptCommand;
import com.neusoft.his.mapper.ChargeItemMapper;
import com.neusoft.his.mapper.PatientAccountMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.PrescriptionMapper;
import com.neusoft.his.mapper.ReceiptMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.ReturnOrderMapper;
import com.neusoft.his.mapper.SettlementMapper;
import com.neusoft.his.mapper.TechOrderMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.MaskUtils;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.ChargeItemVO;
import com.neusoft.his.vo.ReceiptVO;
import com.neusoft.his.vo.SettlementVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 收费、退费与凭据（FR-04/05/06/08/09/11/12/20；BR-03/04/06/07/08/10/18）。
 * 一个公开方法即一条同步业务用例；跨聚合联动在本方法事务内完成，失败全部回滚。
 */
@Service
public class SettlementAppService {

    private final SettlementMapper settlementMapper;
    private final ChargeItemMapper chargeItemMapper;
    private final ReceiptMapper receiptMapper;
    private final RegistrationMapper registrationMapper;
    private final TechOrderMapper techOrderMapper;
    private final PrescriptionMapper prescriptionMapper;
    private final ReturnOrderMapper returnOrderMapper;
    private final PatientMapper patientMapper;
    private final PatientAccountMapper patientAccountMapper;
    private final NoGenerator noGenerator;
    private final BusinessLogService businessLogService;
    private final MessageService messageService;
    private final MedicalCardDemoService medicalCardDemoService;
    private final SimulatedNotificationService notificationService;

    public SettlementAppService(SettlementMapper settlementMapper, ChargeItemMapper chargeItemMapper,
                                ReceiptMapper receiptMapper, RegistrationMapper registrationMapper,
                                TechOrderMapper techOrderMapper, PrescriptionMapper prescriptionMapper,
                                ReturnOrderMapper returnOrderMapper, PatientMapper patientMapper,
                                PatientAccountMapper patientAccountMapper, NoGenerator noGenerator,
                        BusinessLogService businessLogService, MessageService messageService,
                        MedicalCardDemoService medicalCardDemoService, SimulatedNotificationService notificationService) {
        this.settlementMapper = settlementMapper;
        this.chargeItemMapper = chargeItemMapper;
        this.receiptMapper = receiptMapper;
        this.registrationMapper = registrationMapper;
        this.techOrderMapper = techOrderMapper;
        this.prescriptionMapper = prescriptionMapper;
        this.returnOrderMapper = returnOrderMapper;
        this.patientMapper = patientMapper;
        this.patientAccountMapper = patientAccountMapper;
        this.noGenerator = noGenerator;
        this.businessLogService = businessLogService;
        this.messageService = messageService;
        this.medicalCardDemoService = medicalCardDemoService;
        this.notificationService = notificationService;
    }

    // ------------------------------------------------------------------ queries

    public List<SettlementVO> listStaff(String status, String sourceType, String keyword, Long registrationId) {
        return settlementMapper.list(trimToNull(status), trimToNull(sourceType), trimToNull(keyword), registrationId, null)
                .stream().map(this::basicVO).toList();
    }

    public List<SettlementVO> listPublic() {
        AuthPrincipal principal = AuthContext.requirePublic();
        return settlementMapper.list(null, null, null, null, principal.getId())
                .stream().map(this::basicVO).toList();
    }

    public SettlementVO getStaffDetail(Long id) {
        return detailVO(id);
    }

    public SettlementVO getPublicDetail(Long id) {
        AuthPrincipal principal = AuthContext.requirePublic();
        requireOwnedByAccount(id, principal.getId());
        return detailVO(id);
    }

    private void requireOwnedByAccount(Long settlementId, Long accountId) {
        Settlement settlement = settlementMapper.selectById(settlementId);
        if (settlement == null) {
            throw BusinessException.badRequest("settlement.notFound");
        }
        Registration registration = registrationMapper.selectById(settlement.getRegistrationId());
        if (registration == null) {
            throw BusinessException.badRequest("settlement.source.notFound");
        }
        Patient patient = patientMapper.selectById(registration.getPatientId());
        if (patient == null || patient.getPatientAccountId() == null || !patient.getPatientAccountId().equals(accountId)) {
            throw BusinessException.forbidden("settlement.notOwned");
        }
    }

    // ------------------------------------------------------------------ create pending

    /**
     * 待收费单唯一创建入口（BR-03：每张来源单据至多一张收费单）。
     * 由来源单据所属领域在落库的同一事务内调用：挂号域创建挂号费收费单；
     * 门诊医生域开立医技申请/处方后创建对应收费单。按 (sourceType, sourceId) 幂等返回已有收费单。
     */
    @Transactional
    public Settlement createPendingSettlement(CreateSettlementCommand command, OperatorType operatorType,
                                              Long operatorId, String operatorName) {
        if (command == null || command.sourceType() == null || command.sourceId() == null
                || command.registrationId() == null || command.receivableAmount() == null
                || command.items() == null || command.items().isEmpty()) {
            throw BusinessException.badRequest("settlement.create.invalidCommand");
        }
        Settlement existing = settlementMapper.selectBySource(command.sourceType().name(), command.sourceId());
        if (existing != null) {
            return existing;
        }
        LocalDateTime now = LocalDateTime.now();
        Registration registration = registrationMapper.selectById(command.registrationId());
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }

        PaymentMethod sourceSelected = null;
        Long sourceSelectedBy = null;
        LocalDateTime sourceSelectedAt = null;
        if (command.sourceType() == SettlementSourceType.REGISTRATION_FEE) {
            if (!command.registrationId().equals(command.sourceId())) {
                throw BusinessException.badRequest("settlement.create.sourceMismatch");
            }
            Registration locked = registrationMapper.selectByIdForUpdate(command.sourceId());
            if (locked == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (locked.getStatus() != RegistrationStatus.WAIT_PAY
                    && locked.getStatus() != RegistrationStatus.RESERVED) {
                throw BusinessException.badRequest("settlement.create.sourceInvalidStatus", locked.getStatus());
            }
            if (locked.getRegistrationFee() == null
                    || locked.getRegistrationFee().compareTo(command.receivableAmount()) != 0) {
                throw BusinessException.badRequest("settlement.source.amountMismatch");
            }
        } else if (command.sourceType() == SettlementSourceType.TECH_ORDER) {
            TechOrder order = techOrderMapper.selectByIdForUpdate(command.sourceId());
            if (order == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (!command.registrationId().equals(order.getRegistrationId())) {
                throw BusinessException.badRequest("settlement.create.sourceMismatch");
            }
            if (order.getStatus() != TechOrderStatus.WAIT_PAY) {
                throw BusinessException.badRequest("settlement.create.sourceInvalidStatus", order.getStatus());
            }
            if (order.getTotalAmount() == null
                    || order.getTotalAmount().compareTo(command.receivableAmount()) != 0) {
                throw BusinessException.badRequest("settlement.source.amountMismatch");
            }
            sourceSelected = order.getSelectedPaymentMethod();
            sourceSelectedBy = order.getSelectedBy();
            sourceSelectedAt = order.getSelectedAt();
        } else {
            Prescription prescription = prescriptionMapper.selectByIdForUpdate(command.sourceId());
            if (prescription == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (!command.registrationId().equals(prescription.getRegistrationId())) {
                throw BusinessException.badRequest("settlement.create.sourceMismatch");
            }
            if (prescription.getStatus() != PrescriptionStatus.WAIT_PAY) {
                throw BusinessException.badRequest("settlement.create.sourceInvalidStatus", prescription.getStatus());
            }
            if (prescription.getTotalAmount() == null
                    || prescription.getTotalAmount().compareTo(command.receivableAmount()) != 0) {
                throw BusinessException.badRequest("settlement.source.amountMismatch");
            }
            sourceSelected = prescription.getSelectedPaymentMethod();
            sourceSelectedBy = prescription.getSelectedBy();
            sourceSelectedAt = prescription.getSelectedAt();
        }

        List<ChargeItem> chargeItems = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        for (CreateSettlementCommand.ChargeItemCommand item : command.items()) {
            if (item == null || item.itemNameSnapshot() == null || item.itemNameSnapshot().isBlank()
                    || item.unitPriceSnapshot() == null || item.quantity() == null || item.quantity() <= 0) {
                throw BusinessException.badRequest("settlement.create.invalidItem");
            }
            BigDecimal amount = item.unitPriceSnapshot().multiply(BigDecimal.valueOf(item.quantity()));
            sum = sum.add(amount);
            ChargeItem chargeItem = new ChargeItem();
            chargeItem.setCategory(item.category() == null || item.category().isBlank()
                    ? command.sourceType().name() : item.category().trim());
            chargeItem.setItemNameSnapshot(item.itemNameSnapshot().trim());
            chargeItem.setUnitPriceSnapshot(item.unitPriceSnapshot());
            chargeItem.setQuantity(item.quantity());
            chargeItem.setAmount(amount);
            chargeItems.add(chargeItem);
        }
        if (sum.compareTo(command.receivableAmount()) != 0) {
            throw BusinessException.badRequest("settlement.create.itemsMismatch");
        }

        Settlement settlement = new Settlement();
        settlement.setSettlementNo(noGenerator.nextSettlementNo());
        settlement.setRegistrationId(command.registrationId());
        settlement.setSourceType(command.sourceType());
        settlement.setSourceId(command.sourceId());
        settlement.setReceivableAmount(command.receivableAmount());
        settlement.setPaidAmount(BigDecimal.ZERO);
        settlement.setRefundedAmount(BigDecimal.ZERO);
        settlement.setStatus(SettlementStatus.WAIT_PAY);
        settlement.setSelectedPaymentMethod(sourceSelected);
        settlement.setSelectedBy(sourceSelectedBy);
        settlement.setSelectedAt(sourceSelectedAt);
        settlement.setCreatedAt(now);
        settlement.setUpdatedAt(now);
        settlementMapper.insert(settlement);
        for (ChargeItem chargeItem : chargeItems) {
            chargeItem.setSettlementId(settlement.getId());
            chargeItemMapper.insert(chargeItem);
        }
        businessLogService.log(BusinessObjectType.SETTLEMENT, settlement.getId(), "CREATE", null,
                SettlementStatus.WAIT_PAY.name(), operatorType, operatorId, operatorName, registration.getPatientId(),
                command.registrationId(), command.receivableAmount(), null,
                "source=" + command.sourceType().name() + ":" + command.sourceId());
        return settlement;
    }

    // ------------------------------------------------------------------ cancel by voided source

    /**
     * 未缴费来源作废后的待收费单取消（REST 入口，要求来源单据已处于作废/取消状态）。
     * 已收费的收费单不能取消，只能走退费。
     */
    @Transactional
    public SettlementVO cancel(Long settlementId, CancelSettlementCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        Settlement settlement = settlementMapper.selectByIdForUpdate(settlementId);
        if (settlement == null) {
            throw BusinessException.badRequest("settlement.notFound");
        }
        if (settlement.getStatus() == SettlementStatus.CANCELLED) {
            throw BusinessException.badRequest("settlement.cancel.alreadyCancelled");
        }
        if (settlement.getStatus() != SettlementStatus.WAIT_PAY) {
            throw BusinessException.conflict("settlement.cancel.notPending", settlement.getStatus());
        }
        String reason = command == null ? null : command.reason();
        cancelWithVoidedSource(settlement, reason, OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), LocalDateTime.now());
        return detailVO(settlementId);
    }

    /**
     * 供医生域/挂号域在「作废未缴费医技申请、处方」或取消挂号的同一事务内调用：
     * 按来源单据定位待收费单并置为 CANCELLED；来源无收费单返回 null；已取消则幂等返回。
     * 调用前来源单据须已完成 WAIT_PAY -> VOIDED（或挂单 CANCELLED）。
     */
    @Transactional
    public SettlementVO cancelPendingByVoidedSource(SettlementSourceType sourceType, Long sourceId, String reason,
                                                    OperatorType operatorType, Long operatorId, String operatorName) {
        if (sourceType == null || sourceId == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        Settlement found = settlementMapper.selectBySource(sourceType.name(), sourceId);
        if (found == null) {
            return null;
        }
        Settlement settlement = settlementMapper.selectByIdForUpdate(found.getId());
        if (settlement == null) {
            return null;
        }
        if (settlement.getStatus() == SettlementStatus.CANCELLED) {
            return detailVO(settlement.getId());
        }
        if (settlement.getStatus() != SettlementStatus.WAIT_PAY) {
            throw BusinessException.conflict("settlement.cancel.notPending", settlement.getStatus());
        }
        cancelWithVoidedSource(settlement, reason, operatorType, operatorId, operatorName, LocalDateTime.now());
        return detailVO(settlement.getId());
    }

    private void cancelWithVoidedSource(Settlement settlement, String reason, OperatorType operatorType,
                                        Long operatorId, String operatorName, LocalDateTime now) {
        lockSourceAndRequireVoided(settlement);
        String cancelReason = reason == null || reason.isBlank() ? "来源单据已作废" : reason.trim();
        settlement.cancel(cancelReason, operatorId, now);
        settlementMapper.update(settlement);
        businessLogService.log(BusinessObjectType.SETTLEMENT, settlement.getId(), "CANCEL",
                SettlementStatus.WAIT_PAY.name(), SettlementStatus.CANCELLED.name(), operatorType, operatorId,
                operatorName, patientIdOf(settlement), settlement.getRegistrationId(),
                settlement.getReceivableAmount(), cancelReason,
                "source=" + settlement.getSourceType().name() + ":" + settlement.getSourceId() + "已作废/取消");
    }

    /** 锁定来源单据并确认其已作废/取消：挂号 CANCELLED、医技 VOIDED、处方 VOIDED。 */
    private void lockSourceAndRequireVoided(Settlement settlement) {
        if (settlement.getSourceType() == SettlementSourceType.REGISTRATION_FEE) {
            Registration registration = registrationMapper.selectByIdForUpdate(settlement.getSourceId());
            if (registration == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (registration.getStatus() != RegistrationStatus.CANCELLED) {
                throw BusinessException.badRequest("settlement.cancel.sourceNotVoided", registration.getStatus());
            }
        } else if (settlement.getSourceType() == SettlementSourceType.TECH_ORDER) {
            TechOrder order = techOrderMapper.selectByIdForUpdate(settlement.getSourceId());
            if (order == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (order.getStatus() != TechOrderStatus.VOIDED) {
                throw BusinessException.badRequest("settlement.cancel.sourceNotVoided", order.getStatus());
            }
        } else {
            Prescription prescription = prescriptionMapper.selectByIdForUpdate(settlement.getSourceId());
            if (prescription == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (prescription.getStatus() != PrescriptionStatus.VOIDED) {
                throw BusinessException.badRequest("settlement.cancel.sourceNotVoided", prescription.getStatus());
            }
        }
    }

    // ------------------------------------------------------------------ pay

    @Transactional
    public SettlementVO pay(Long settlementId, PaySettlementCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (command == null || command.paymentMethod() == null) {
            throw BusinessException.badRequest("settlement.paymentMethod.required");
        }
        // P1-A：医保卡（演示）只有取得当前收费员的一次性模拟读卡授权后才可收费；两种原有方式不受影响。
        if (!command.paymentMethod().isAvailableNow()) {
            throw BusinessException.badRequest("settlement.paymentMethod.invalid");
        }
        LocalDateTime now = LocalDateTime.now();
        Settlement settlement = settlementMapper.selectByIdForUpdate(settlementId);
        if (settlement == null) {
            throw BusinessException.badRequest("settlement.notFound");
        }
        if (settlement.getStatus() != SettlementStatus.WAIT_PAY) {
            throw BusinessException.conflict("settlement.pay.invalidStatus", settlement.getStatus());
        }
        validateChargeItemsMatch(settlement);

        if (settlement.getSelectedPaymentMethod() != null
                && settlement.getSelectedPaymentMethod() != command.paymentMethod()
                && !Boolean.TRUE.equals(command.patientConfirmedChange())) {
            throw BusinessException.badRequest("settlement.paymentMethod.cannotChangeSilently");
        }
        Registration registration = registrationMapper.selectById(settlement.getRegistrationId());
        Long patientId = registration == null ? null : registration.getPatientId();
        String fromSourceStatus = null;
        BusinessObjectType sourceObjectType = null;
        Long sourceBusinessId = null;

        if (settlement.getSourceType() == SettlementSourceType.REGISTRATION_FEE) {
            Registration locked = registrationMapper.selectByIdForUpdate(settlement.getSourceId());
            if (locked == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (locked.getStatus() != com.neusoft.his.common.enums.RegistrationStatus.WAIT_PAY
                    && locked.getStatus() != com.neusoft.his.common.enums.RegistrationStatus.RESERVED) {
                throw BusinessException.badRequest("registration.pay.invalidStatus", locked.getStatus());
            }
            if (locked.getRegistrationFee().compareTo(settlement.getReceivableAmount()) != 0) {
                throw BusinessException.badRequest("settlement.source.amountMismatch");
            }
            fromSourceStatus = locked.getStatus().name();
            locked.markPaid(now);
            registrationMapper.update(locked);
            sourceObjectType = BusinessObjectType.REGISTRATION;
            sourceBusinessId = locked.getId();
        } else if (settlement.getSourceType() == SettlementSourceType.TECH_ORDER) {
            TechOrder order = techOrderMapper.selectByIdForUpdate(settlement.getSourceId());
            if (order == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (order.getStatus() != TechOrderStatus.WAIT_PAY) {
                throw BusinessException.badRequest("techOrder.pay.invalidStatus", order.getStatus());
            }
            if (order.getTotalAmount().compareTo(settlement.getReceivableAmount()) != 0) {
                throw BusinessException.badRequest("settlement.source.amountMismatch");
            }
            syncSelectedPaymentMethod(settlement, order.getSelectedPaymentMethod(), order.getSelectedBy(), order.getSelectedAt());
            fromSourceStatus = order.getStatus().name();
            order.markPaid();
            techOrderMapper.update(order);
            sourceObjectType = BusinessObjectType.TECH_ORDER;
            sourceBusinessId = order.getId();
        } else {
            Prescription prescription = prescriptionMapper.selectByIdForUpdate(settlement.getSourceId());
            if (prescription == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            if (prescription.getStatus() != PrescriptionStatus.WAIT_PAY) {
                throw BusinessException.badRequest("prescription.pay.invalidStatus", prescription.getStatus());
            }
            String reviewStatus = prescriptionMapper.selectLatestReviewStatus(prescription.getId());
            if (reviewStatus != null && !"APPROVED".equals(reviewStatus)) {
                throw BusinessException.badRequest("prescription.review.notApproved");
            }
            if (prescription.getTotalAmount().compareTo(settlement.getReceivableAmount()) != 0) {
                throw BusinessException.badRequest("settlement.source.amountMismatch");
            }
            syncSelectedPaymentMethod(settlement, prescription.getSelectedPaymentMethod(),
                    prescription.getSelectedBy(), prescription.getSelectedAt());
            fromSourceStatus = prescription.getStatus().name();
            prescription.markPaid();
            prescriptionMapper.update(prescription);
            sourceObjectType = BusinessObjectType.PRESCRIPTION;
            sourceBusinessId = prescription.getId();
        }

        // 验收修正：所有来源状态/金额/选定方式校验通过后才消费一次性医保卡演示令牌；之前任一失败不损耗令牌。
        if (command.paymentMethod() == PaymentMethod.MEDICAL_INSURANCE_CARD_DEMO) {
            medicalCardDemoService.consume(operator.getId(), command.demoMedicalCardToken(), now);
        }
        settlement.pay(command.paymentMethod(), command.changeReason(), operator.getId(), now);
        settlementMapper.update(settlement);

        Receipt paper = ensurePaperReceipt(settlement, now);

        businessLogService.log(BusinessObjectType.SETTLEMENT, settlement.getId(), "PAY",
                SettlementStatus.WAIT_PAY.name(), SettlementStatus.PAID.name(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), patientId, settlement.getRegistrationId(),
                settlement.getPaidAmount(), null,
                "selected=" + settlement.getSelectedPaymentMethod()
                        + ",method=" + settlement.getPaymentMethod()
                        + (settlement.getPaymentMethodChangedReason() == null ? ""
                        : ",changedReason=" + settlement.getPaymentMethodChangedReason())
                        + (settlement.getPaymentMethod() == PaymentMethod.MEDICAL_INSURANCE_CARD_DEMO
                        ? ",demoMedicalCard=verified-once" : "")
                        + ",receipt=" + paper.getReceiptNo());
        businessLogService.log(sourceObjectType, sourceBusinessId, "PAY",
                fromSourceStatus, sourceObjectType == BusinessObjectType.REGISTRATION
                        ? "WAIT_CONSULTATION" : (sourceObjectType == BusinessObjectType.TECH_ORDER ? "WAIT_EXECUTE" : "WAIT_DISPENSE"),
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), patientId,
                settlement.getRegistrationId(), settlement.getPaidAmount(), null,
                "settlement=" + settlement.getSettlementNo());

        return detailVO(settlementId);
    }

    private void syncSelectedPaymentMethod(Settlement settlement, PaymentMethod sourceSelected, Long sourceSelectedBy,
                                           LocalDateTime sourceSelectedAt) {
        if (settlement.getSelectedPaymentMethod() == null && sourceSelected != null) {
            settlement.setSelectedPaymentMethod(sourceSelected);
            settlement.setSelectedBy(sourceSelectedBy);
            settlement.setSelectedAt(sourceSelectedAt);
        }
        if (settlement.getSelectedPaymentMethod() != null && sourceSelected != null
                && settlement.getSelectedPaymentMethod() != sourceSelected) {
            throw BusinessException.conflict("settlement.paymentMethod.sourceMismatch");
        }
    }

    // ------------------------------------------------------------------ refund

    @Transactional
    public SettlementVO refund(Long settlementId, RefundSettlementCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        LocalDateTime now = LocalDateTime.now();
        Settlement settlement = settlementMapper.selectByIdForUpdate(settlementId);
        if (settlement == null) {
            throw BusinessException.badRequest("settlement.notFound");
        }
        if (settlement.getSourceType() == SettlementSourceType.REGISTRATION_FEE) {
            throw BusinessException.badRequest("settlement.refund.registrationViaCancel");
        }
        String reason = command == null ? null : trimToNull(command.reason());
        Long patientId = patientIdOf(settlement);
        String fromSourceStatus;

        if (settlement.getSourceType() == SettlementSourceType.TECH_ORDER) {
            TechOrder order = techOrderMapper.selectByIdForUpdate(settlement.getSourceId());
            if (order == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            order.validateRefundable();
            if (command == null || !Boolean.TRUE.equals(command.noticeConfirmed())) {
                throw BusinessException.badRequest("settlement.refund.techNoticeRequired");
            }
            if (reason == null) {
                throw BusinessException.badRequest("settlement.refund.reasonRequired");
            }
            settlement.refund(reason, operator.getId(), now);
            settlementMapper.update(settlement);
            fromSourceStatus = order.getStatus().name();
            order.markRefunded(operator.getId(), reason, now);
            techOrderMapper.update(order);

            businessLogService.log(BusinessObjectType.TECH_ORDER, order.getId(), "REFUND_NOTICE_CONFIRMED",
                    TechOrderStatus.WAIT_EXECUTE.name(), TechOrderStatus.WAIT_EXECUTE.name(), OperatorType.STAFF,
                    operator.getId(), operator.getDisplayName(), patientId, settlement.getRegistrationId(),
                    settlement.getPaidAmount(), reason, "已向患者说明：该项目尚未实际执行，退费后项目取消");
            businessLogService.log(BusinessObjectType.TECH_ORDER, order.getId(), "REFUND",
                    fromSourceStatus, TechOrderStatus.REFUNDED.name(), OperatorType.STAFF, operator.getId(),
                    operator.getDisplayName(), patientId, settlement.getRegistrationId(), settlement.getPaidAmount(),
                    reason, "settlement=" + settlement.getSettlementNo());
        } else {
            Prescription prescription = prescriptionMapper.selectByIdForUpdate(settlement.getSourceId());
            if (prescription == null) {
                throw BusinessException.badRequest("settlement.source.notFound");
            }
            prescription.validateRefundable();
            if (reason == null) {
                throw BusinessException.badRequest("settlement.refund.reasonRequired");
            }
            settlement.refund(reason, operator.getId(), now);
            settlementMapper.update(settlement);
            fromSourceStatus = prescription.getStatus().name();
            prescription.markRefunded(now);
            prescriptionMapper.update(prescription);
            businessLogService.log(BusinessObjectType.PRESCRIPTION, prescription.getId(), "REFUND",
                    fromSourceStatus, PrescriptionStatus.REFUNDED.name(), OperatorType.STAFF, operator.getId(),
                    operator.getDisplayName(), patientId, settlement.getRegistrationId(), settlement.getPaidAmount(),
                    reason, "settlement=" + settlement.getSettlementNo());
        }
        businessLogService.log(BusinessObjectType.SETTLEMENT, settlement.getId(), "REFUND",
                SettlementStatus.PAID.name(), SettlementStatus.REFUNDED.name(), OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), patientId, settlement.getRegistrationId(), settlement.getRefundedAmount(),
                reason, "method=" + settlement.getPaymentMethod());
        notificationService.refundAccepted(settlement, patientId, now);
        return detailVO(settlementId);
    }

    /** 收费员凭药房核收的退药单完成退药退费：收费单、退药单、处方三单在同一事务联动（BR-08 / WF-PHA-03）。 */
    @Transactional
    public SettlementVO refundReturnOrder(Long returnOrderId, RefundReturnOrderCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        LocalDateTime now = LocalDateTime.now();
        ReturnOrder returnOrder = returnOrderMapper.selectByIdForUpdate(returnOrderId);
        if (returnOrder == null) {
            throw BusinessException.badRequest("settlement.returnOrder.notFound");
        }
        if (returnOrder.getStatus() != ReturnOrderStatus.WAIT_REFUND) {
            throw BusinessException.badRequest("settlement.returnOrder.invalidStatus", returnOrder.getStatus());
        }
        Settlement settlement = settlementMapper.selectByIdForUpdate(returnOrder.getSettlementId());
        if (settlement == null) {
            throw BusinessException.badRequest("settlement.notFound");
        }
        Prescription prescription = prescriptionMapper.selectByIdForUpdate(returnOrder.getPrescriptionId());
        if (prescription == null) {
            throw BusinessException.badRequest("settlement.source.notFound");
        }
        String reason = command == null || command.reason() == null || command.reason().isBlank()
                ? "退药退费" : command.reason().trim();
        Long patientId = patientIdOf(settlement);

        settlement.refund(reason, operator.getId(), now);
        settlementMapper.update(settlement);
        returnOrder.completeRefund(now);
        returnOrderMapper.update(returnOrder);
        String prescriptionFrom = prescription.getStatus().name();
        prescription.markReturned(now);
        prescriptionMapper.update(prescription);

        businessLogService.log(BusinessObjectType.RETURN_ORDER, returnOrder.getId(), "REFUND",
                ReturnOrderStatus.WAIT_REFUND.name(), ReturnOrderStatus.COMPLETED.name(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), patientId, settlement.getRegistrationId(),
                settlement.getRefundedAmount(), reason, "returnNo=" + returnOrder.getReturnNo());
        businessLogService.log(BusinessObjectType.PRESCRIPTION, prescription.getId(), "RETURN",
                prescriptionFrom, PrescriptionStatus.RETURNED.name(), OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), patientId, settlement.getRegistrationId(), settlement.getRefundedAmount(),
                reason, "settlement=" + settlement.getSettlementNo());
        businessLogService.log(BusinessObjectType.SETTLEMENT, settlement.getId(), "REFUND",
                SettlementStatus.PAID.name(), SettlementStatus.REFUNDED.name(), OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), patientId, settlement.getRegistrationId(), settlement.getRefundedAmount(),
                reason, "method=" + settlement.getPaymentMethod() + ",returnOrder=" + returnOrder.getReturnNo());
        notificationService.refundAccepted(settlement, patientId, now);
        return detailVO(settlement.getId());
    }

    // ------------------------------------------------------------------ receipt email (simulated)

    @Transactional
    public ReceiptVO sendEmailReceipt(Long settlementId, SendEmailReceiptCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        LocalDateTime now = LocalDateTime.now();
        Settlement settlement = settlementMapper.selectById(settlementId);
        if (settlement == null) {
            throw BusinessException.badRequest("settlement.notFound");
        }
        if (settlement.getStatus() != SettlementStatus.PAID && settlement.getStatus() != SettlementStatus.REFUNDED) {
            throw BusinessException.badRequest("settlement.receipt.notPaid");
        }
        String email = command == null ? null : trimToNull(command.email());
        if (email == null) {
            email = resolveAccountEmail(settlement);
        }
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw BusinessException.badRequest("settlement.email.invalid");
        }
        Receipt receipt = new Receipt();
        receipt.setReceiptNo(noGenerator.nextReceiptNo());
        receipt.setSettlementId(settlement.getId());
        receipt.setReceiptType("ELECTRONIC");
        receipt.setRecipientEmail(email);
        receipt.setSendStatus("SIMULATED_SENT");
        receipt.setSentAt(now);
        receiptMapper.insert(receipt);
        businessLogService.log(BusinessObjectType.SETTLEMENT, settlement.getId(), "RECEIPT_EMAIL_SENT",
                null, null, OperatorType.STAFF, operator.getId(), operator.getDisplayName(), patientIdOf(settlement),
                settlement.getRegistrationId(), null, null, "模拟发送电子凭据至 " + MaskUtils.maskEmail(email));
        return toReceiptVO(receipt);
    }

    private String resolveAccountEmail(Settlement settlement) {
        Registration registration = registrationMapper.selectById(settlement.getRegistrationId());
        if (registration == null) {
            return null;
        }
        Patient patient = patientMapper.selectById(registration.getPatientId());
        if (patient == null || patient.getPatientAccountId() == null) {
            return null;
        }
        PatientAccount account = patientAccountMapper.selectById(patient.getPatientAccountId());
        return account == null ? null : account.getEmail();
    }

    // ------------------------------------------------------------------ VO assembly

    private SettlementVO detailVO(Long settlementId) {
        Settlement s = settlementMapper.selectById(settlementId);
        if (s == null) {
            throw BusinessException.badRequest("settlement.notFound");
        }
        List<ChargeItemVO> items = chargeItemMapper.listBySettlementId(settlementId).stream()
                .map(SettlementAppService::toChargeItemVO).toList();
        List<ReceiptVO> receipts = receiptMapper.listBySettlementId(settlementId).stream()
                .map(SettlementAppService::toReceiptVO).toList();
        boolean canPay = s.getStatus() == SettlementStatus.WAIT_PAY;
        boolean canRefund = false;
        String refundBlockedReason = null;
        Long returnOrderId = null;
        if (s.getStatus() == SettlementStatus.PAID) {
            if (s.getSourceType() == SettlementSourceType.REGISTRATION_FEE) {
                refundBlockedReason = messageService.resolve("settlement.refund.registrationViaCancel");
            } else if (s.getSourceType() == SettlementSourceType.TECH_ORDER) {
                TechOrder order = techOrderMapper.selectById(s.getSourceId());
                if (order == null) {
                    refundBlockedReason = messageService.resolve("settlement.source.notFound");
                } else {
                    try {
                        order.validateRefundable();
                        canRefund = true;
                    } catch (BusinessException e) {
                        refundBlockedReason = messageService.resolve(e.getMessageKey(), e.getArgs());
                    }
                }
            } else {
                Prescription prescription = prescriptionMapper.selectById(s.getSourceId());
                if (prescription == null) {
                    refundBlockedReason = messageService.resolve("settlement.source.notFound");
                } else if (prescription.getStatus() == PrescriptionStatus.DISPENSED) {
                    ReturnOrder returnOrder = returnOrderMapper.selectByPrescriptionId(prescription.getId());
                    if (returnOrder != null && returnOrder.getStatus() == ReturnOrderStatus.WAIT_REFUND) {
                        canRefund = true;
                        returnOrderId = returnOrder.getId();
                    } else {
                        returnOrderId = returnOrder == null ? null : returnOrder.getId();
                        refundBlockedReason = messageService.resolve("prescription.refund.dispensedNeedsReturn");
                    }
                } else {
                    try {
                        prescription.validateRefundable();
                        canRefund = true;
                    } catch (BusinessException e) {
                        refundBlockedReason = messageService.resolve(e.getMessageKey(), e.getArgs());
                    }
                }
            }
        } else if (s.getStatus() == SettlementStatus.REFUNDED) {
            refundBlockedReason = messageService.resolve("settlement.refund.alreadyRefunded");
        } else if (s.getStatus() == SettlementStatus.CANCELLED) {
            refundBlockedReason = messageService.resolve("settlement.refund.cancelled");
        }
        return buildVO(s, items, receipts, canPay, canRefund, refundBlockedReason, returnOrderId);
    }

    private SettlementVO basicVO(Settlement s) {
        return buildVO(s, List.of(), List.of(), false, false, null, null);
    }

    private SettlementVO buildVO(Settlement s, List<ChargeItemVO> items, List<ReceiptVO> receipts,
                                 boolean canPay, boolean canRefund, String refundBlockedReason, Long returnOrderId) {
        return new SettlementVO(
                s.getId(), s.getSettlementNo(), s.getRegistrationId(), s.getRegistrationNo(), s.getPatientName(),
                s.getSourceType() == null ? null : s.getSourceType().name(), s.getSourceId(), s.getSourceNo(),
                s.getSourceStatus(), s.getSourceSummary(),
                s.getReceivableAmount(), s.getPaidAmount(), s.getRefundedAmount(),
                s.getStatus() == null ? null : s.getStatus().name(),
                s.getSelectedPaymentMethod() == null ? null : s.getSelectedPaymentMethod().name(),
                s.getPaymentMethod() == null ? null : s.getPaymentMethod().name(),
                s.getPaymentMethodChangedReason(), DateFormats.format(s.getPaidAt()), DateFormats.format(s.getRefundedAt()),
                s.getRefundReason(), DateFormats.format(s.getCreatedAt()),
                s.getReceiptNo(), s.getReceiptType(), s.getReceiptStatus(),
                items, receipts, canPay, canRefund, refundBlockedReason, returnOrderId,
                s.getCancelReason(), DateFormats.format(s.getCancelledAt()));
    }

    private Receipt ensurePaperReceipt(Settlement settlement, LocalDateTime now) {
        List<Receipt> existing = receiptMapper.listBySettlementId(settlement.getId());
        for (Receipt receipt : existing) {
            if ("PAPER".equals(receipt.getReceiptType())) {
                return receipt;
            }
        }
        Receipt receipt = new Receipt();
        receipt.setReceiptNo(noGenerator.nextReceiptNo());
        receipt.setSettlementId(settlement.getId());
        receipt.setReceiptType("PAPER");
        receipt.setSendStatus("GENERATED");
        receipt.setSentAt(now);
        receiptMapper.insert(receipt);
        return receipt;
    }

    private void validateChargeItemsMatch(Settlement settlement) {
        List<ChargeItem> items = chargeItemMapper.listBySettlementId(settlement.getId());
        if (items.isEmpty()) {
            return;
        }
        BigDecimal sum = items.stream().map(ChargeItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(settlement.getReceivableAmount()) != 0) {
            throw BusinessException.badRequest("settlement.source.amountMismatch");
        }
    }

    private Long patientIdOf(Settlement settlement) {
        Registration registration = registrationMapper.selectById(settlement.getRegistrationId());
        return registration == null ? null : registration.getPatientId();
    }

    private static ChargeItemVO toChargeItemVO(ChargeItem item) {
        return new ChargeItemVO(item.getId(), item.getCategory(), item.getItemNameSnapshot(),
                item.getUnitPriceSnapshot(), item.getQuantity(), item.getAmount());
    }

    private static ReceiptVO toReceiptVO(Receipt receipt) {
        return new ReceiptVO(receipt.getId(), receipt.getReceiptNo(), receipt.getSettlementId(),
                receipt.getReceiptType(), MaskUtils.maskEmail(receipt.getRecipientEmail()),
                receipt.getSendStatus(), DateFormats.format(receipt.getSentAt()), DateFormats.format(receipt.getCreatedAt()));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
