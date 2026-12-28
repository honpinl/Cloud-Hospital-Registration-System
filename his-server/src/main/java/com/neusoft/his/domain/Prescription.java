package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.PrescriptionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 处方（收费侧所需字段与退费守卫；开方与发药由范天辰/张鹏飞实现）。 */
public class Prescription {
    private Long id;
    private String prescriptionNo;
    private Long registrationId;
    private Long doctorId;
    private PrescriptionStatus status;
    private BigDecimal totalAmount;
    private PaymentMethod selectedPaymentMethod;
    private Long selectedBy;
    private LocalDateTime selectedAt;
    private LocalDateTime dispensedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public void markPaid() {
        if (status != PrescriptionStatus.WAIT_PAY) {
            throw BusinessException.conflict("prescription.pay.invalidStatus", status);
        }
        this.status = PrescriptionStatus.WAIT_DISPENSE;
    }

    /** 发药（FR-32）：仅已缴费待发药（WAIT_DISPENSE）可发药；未缴费处方不得发药。 */
    public void markDispensed(LocalDateTime now) {
        if (status != PrescriptionStatus.WAIT_DISPENSE) {
            throw BusinessException.badRequest("pharmacy.dispense.invalidStatus", status);
        }
        this.status = PrescriptionStatus.DISPENSED;
        this.dispensedAt = now;
        this.updatedAt = now;
    }

    /**
     * 医生作废未缴费处方：仅开方医生本人、且 WAIT_PAY -> VOIDED（FR-30）。
     * 已缴费只能由收费员退费；作废不生成退费，同事务由应用服务取消对应待收费单。
     */
    public void voidUnpaid(Long operatorDoctorId, LocalDateTime now) {
        if (operatorDoctorId == null || !operatorDoctorId.equals(doctorId)) {
            throw BusinessException.forbidden("prescription.void.notPrescribingDoctor");
        }
        if (status != PrescriptionStatus.WAIT_PAY) {
            throw BusinessException.badRequest("prescription.void.invalidStatus", status);
        }
        this.status = PrescriptionStatus.VOIDED;
        this.updatedAt = now;
    }

    /** 未发药处方可退；已发药处方只能走退药单联动退费（BR-07/BR-08）。 */
    public void validateRefundable() {
        if (status == PrescriptionStatus.WAIT_PAY) {
            throw BusinessException.badRequest("prescription.refund.unpaid");
        }
        if (status == PrescriptionStatus.REFUNDED) {
            throw BusinessException.badRequest("prescription.refund.alreadyRefunded");
        }
        if (status == PrescriptionStatus.VOIDED) {
            throw BusinessException.badRequest("prescription.refund.voided");
        }
        if (status == PrescriptionStatus.DISPENSED) {
            throw BusinessException.badRequest("prescription.refund.dispensedNeedsReturn");
        }
        if (status == PrescriptionStatus.RETURNED) {
            throw BusinessException.badRequest("prescription.refund.alreadyReturned");
        }
        if (status != PrescriptionStatus.WAIT_DISPENSE) {
            throw BusinessException.badRequest("prescription.refund.invalidStatus", status);
        }
    }

    public void markRefunded(LocalDateTime now) {
        validateRefundable();
        this.status = PrescriptionStatus.REFUNDED;
        this.updatedAt = now;
    }

    /** 退药退费完成后：DISPENSED -> RETURNED。 */
    public void markReturned(LocalDateTime now) {
        if (status != PrescriptionStatus.DISPENSED) {
            throw BusinessException.badRequest("prescription.return.invalidStatus", status);
        }
        this.status = PrescriptionStatus.RETURNED;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPrescriptionNo() { return prescriptionNo; }
    public void setPrescriptionNo(String prescriptionNo) { this.prescriptionNo = prescriptionNo; }
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public PrescriptionStatus getStatus() { return status; }
    public void setStatus(PrescriptionStatus status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public PaymentMethod getSelectedPaymentMethod() { return selectedPaymentMethod; }
    public void setSelectedPaymentMethod(PaymentMethod selectedPaymentMethod) { this.selectedPaymentMethod = selectedPaymentMethod; }
    public Long getSelectedBy() { return selectedBy; }
    public void setSelectedBy(Long selectedBy) { this.selectedBy = selectedBy; }
    public LocalDateTime getSelectedAt() { return selectedAt; }
    public void setSelectedAt(LocalDateTime selectedAt) { this.selectedAt = selectedAt; }
    public LocalDateTime getDispensedAt() { return dispensedAt; }
    public void setDispensedAt(LocalDateTime dispensedAt) { this.dispensedAt = dispensedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
