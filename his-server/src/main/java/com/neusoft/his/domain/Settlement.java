package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.common.enums.SettlementStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收费单聚合根：一张收费单只做一次全额收费、一次全额退费；退费更新原收费单，不新建负收费单。
 * selectedPaymentMethod = 医生/收费员询问患者后选定的方式；paymentMethod = 实际收款方式（BR-18）。
 */
public class Settlement {

    private Long id;
    private String settlementNo;
    private Long registrationId;
    private SettlementSourceType sourceType;
    private Long sourceId;
    private BigDecimal receivableAmount;
    private BigDecimal paidAmount;
    private BigDecimal refundedAmount;
    private SettlementStatus status;
    private PaymentMethod selectedPaymentMethod;
    private Long selectedBy;
    private LocalDateTime selectedAt;
    private PaymentMethod paymentMethod;
    private String paymentMethodChangedReason;
    private Long paidBy;
    private LocalDateTime paidAt;
    private String refundReason;
    private Long refundedBy;
    private LocalDateTime refundedAt;
    private LocalDateTime simulatedArrivalAt;
    private String cancelReason;
    private Long cancelledBy;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // 以下为查询展示字段（非表列）
    private String patientName;
    private String registrationNo;
    private String sourceNo;
    private String sourceStatus;
    private String sourceSummary;
    private String receiptNo;
    private String receiptType;
    private String receiptStatus;

    public boolean requiresPreselectedPaymentMethod() {
        return sourceType == SettlementSourceType.TECH_ORDER || sourceType == SettlementSourceType.PRESCRIPTION;
    }

    /**
     * 收费：WAIT_PAY -> PAID。
     * 医技/处方收费必须已有医生选定方式；收费员按已选方式收款，若改选必须提供患者确认后的变更原因并留痕（BR-18）。
     * 挂号费发生在医生接诊前，由收费员询问患者后选择并实际收款（P-23 暂定口径，不宣称已最终确认）。
     */
    public void pay(PaymentMethod actualMethod, String changeReason, Long cashierId, LocalDateTime now) {
        if (status != SettlementStatus.WAIT_PAY) {
            throw BusinessException.conflict("settlement.pay.invalidStatus", status);
        }
        if (actualMethod == null) {
            throw BusinessException.badRequest("settlement.paymentMethod.required");
        }
        if (requiresPreselectedPaymentMethod() && selectedPaymentMethod == null) {
            throw BusinessException.badRequest("settlement.paymentMethod.notSelected");
        }
        if (selectedPaymentMethod != null && selectedPaymentMethod != actualMethod) {
            if (changeReason == null || changeReason.isBlank()) {
                throw BusinessException.badRequest("settlement.paymentMethod.cannotChangeSilently");
            }
            // BR-18：改选只记录实际支付方式与改选原因，保留医生原选定方式（selected* 不被覆盖）
            this.paymentMethodChangedReason = changeReason.trim();
        } else if (selectedPaymentMethod == null) {
            // 挂号费：收费员询问患者后选择（P-23 待确认的暂定口径）
            this.selectedPaymentMethod = actualMethod;
            this.selectedBy = cashierId;
            this.selectedAt = now;
        }
        this.paymentMethod = actualMethod;
        this.paidAmount = this.receivableAmount;
        this.paidBy = cashierId;
        this.paidAt = now;
        this.status = SettlementStatus.PAID;
    }

    /**
     * 来源单据作废/取消后取消待收费单：仅 WAIT_PAY -> CANCELLED。
     * 未发生收款，因此不写退费金额、不生成凭据；已收费只能走退费。幂等重试由应用服务处理。
     */
    public void cancel(String reason, Long operatorId, LocalDateTime now) {
        if (status == SettlementStatus.CANCELLED) {
            throw BusinessException.badRequest("settlement.cancel.alreadyCancelled");
        }
        if (status != SettlementStatus.WAIT_PAY) {
            throw BusinessException.conflict("settlement.cancel.notPending", status);
        }
        this.status = SettlementStatus.CANCELLED;
        this.cancelReason = reason == null || reason.isBlank() ? null : reason.trim();
        this.cancelledBy = operatorId;
        this.cancelledAt = now;
    }

    /** 退费：PAID -> REFUNDED，整单全额、沿用原实际支付方式；不新建负收费单。 */
    public void refund(String reason, Long cashierId, LocalDateTime now) {
        if (status == SettlementStatus.REFUNDED) {
            throw BusinessException.badRequest("settlement.refund.alreadyRefunded");
        }
        if (status != SettlementStatus.PAID) {
            throw BusinessException.badRequest("settlement.refund.notPaid", status);
        }
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("settlement.refund.reasonRequired");
        }
        this.status = SettlementStatus.REFUNDED;
        this.refundedAmount = this.paidAmount;
        this.refundReason = reason.trim();
        this.refundedBy = cashierId;
        this.refundedAt = now;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSettlementNo() { return settlementNo; }
    public void setSettlementNo(String settlementNo) { this.settlementNo = settlementNo; }
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
    public SettlementSourceType getSourceType() { return sourceType; }
    public void setSourceType(SettlementSourceType sourceType) { this.sourceType = sourceType; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public BigDecimal getReceivableAmount() { return receivableAmount; }
    public void setReceivableAmount(BigDecimal receivableAmount) { this.receivableAmount = receivableAmount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
    public void setRefundedAmount(BigDecimal refundedAmount) { this.refundedAmount = refundedAmount; }
    public SettlementStatus getStatus() { return status; }
    public void setStatus(SettlementStatus status) { this.status = status; }
    public PaymentMethod getSelectedPaymentMethod() { return selectedPaymentMethod; }
    public void setSelectedPaymentMethod(PaymentMethod selectedPaymentMethod) { this.selectedPaymentMethod = selectedPaymentMethod; }
    public Long getSelectedBy() { return selectedBy; }
    public void setSelectedBy(Long selectedBy) { this.selectedBy = selectedBy; }
    public LocalDateTime getSelectedAt() { return selectedAt; }
    public void setSelectedAt(LocalDateTime selectedAt) { this.selectedAt = selectedAt; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getPaymentMethodChangedReason() { return paymentMethodChangedReason; }
    public void setPaymentMethodChangedReason(String paymentMethodChangedReason) { this.paymentMethodChangedReason = paymentMethodChangedReason; }
    public Long getPaidBy() { return paidBy; }
    public void setPaidBy(Long paidBy) { this.paidBy = paidBy; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
    public Long getRefundedBy() { return refundedBy; }
    public void setRefundedBy(Long refundedBy) { this.refundedBy = refundedBy; }
    public LocalDateTime getRefundedAt() { return refundedAt; }
    public void setRefundedAt(LocalDateTime refundedAt) { this.refundedAt = refundedAt; }
    public LocalDateTime getSimulatedArrivalAt() { return simulatedArrivalAt; }
    public void setSimulatedArrivalAt(LocalDateTime simulatedArrivalAt) { this.simulatedArrivalAt = simulatedArrivalAt; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public Long getCancelledBy() { return cancelledBy; }
    public void setCancelledBy(Long cancelledBy) { this.cancelledBy = cancelledBy; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }
    public String getRegistrationNo() { return registrationNo; }
    public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
    public String getSourceNo() { return sourceNo; }
    public void setSourceNo(String sourceNo) { this.sourceNo = sourceNo; }
    public String getSourceStatus() { return sourceStatus; }
    public void setSourceStatus(String sourceStatus) { this.sourceStatus = sourceStatus; }
    public String getSourceSummary() { return sourceSummary; }
    public void setSourceSummary(String sourceSummary) { this.sourceSummary = sourceSummary; }
    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public String getReceiptType() { return receiptType; }
    public void setReceiptType(String receiptType) { this.receiptType = receiptType; }
    public String getReceiptStatus() { return receiptStatus; }
    public void setReceiptStatus(String receiptStatus) { this.receiptStatus = receiptStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
