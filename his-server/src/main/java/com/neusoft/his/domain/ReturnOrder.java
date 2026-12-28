package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.ReturnOrderStatus;

import java.time.LocalDateTime;

/** 退药单（药房核收生成 WAIT_REFUND；收费员联动退费完成后 COMPLETED）。 */
public class ReturnOrder {
    private Long id;
    private String returnNo;
    private Long dispenseRecordId;
    private Long prescriptionId;
    private Long settlementId;
    private Long pharmacistId;
    private ReturnOrderStatus status;
    private String reason;
    private LocalDateTime acceptedAt;
    private LocalDateTime refundedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 药房核收退回药品并生成待退费退药单（BR-08 第一阶段事务）。
     * 核收只回补库存、生成 WAIT_REFUND 退药单；处方保持 DISPENSED，退费由收费员在第二阶段完成。
     */
    public static ReturnOrder accepted(String returnNo, Long dispenseRecordId, Long prescriptionId,
                                       Long settlementId, Long pharmacistId, String reason, LocalDateTime now) {
        ReturnOrder order = new ReturnOrder();
        order.returnNo = returnNo;
        order.dispenseRecordId = dispenseRecordId;
        order.prescriptionId = prescriptionId;
        order.settlementId = settlementId;
        order.pharmacistId = pharmacistId;
        order.status = ReturnOrderStatus.WAIT_REFUND;
        order.reason = reason;
        order.acceptedAt = now;
        order.createdAt = now;
        order.updatedAt = now;
        return order;
    }

    public void completeRefund(LocalDateTime now) {
        if (status != ReturnOrderStatus.WAIT_REFUND) {
            throw BusinessException.badRequest("returnOrder.refund.invalidStatus", status);
        }
        this.status = ReturnOrderStatus.COMPLETED;
        this.refundedAt = now;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getReturnNo() { return returnNo; }
    public void setReturnNo(String returnNo) { this.returnNo = returnNo; }
    public Long getDispenseRecordId() { return dispenseRecordId; }
    public void setDispenseRecordId(Long dispenseRecordId) { this.dispenseRecordId = dispenseRecordId; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public Long getSettlementId() { return settlementId; }
    public void setSettlementId(Long settlementId) { this.settlementId = settlementId; }
    public Long getPharmacistId() { return pharmacistId; }
    public void setPharmacistId(Long pharmacistId) { this.pharmacistId = pharmacistId; }
    public ReturnOrderStatus getStatus() { return status; }
    public void setStatus(ReturnOrderStatus status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(LocalDateTime acceptedAt) { this.acceptedAt = acceptedAt; }
    public LocalDateTime getRefundedAt() { return refundedAt; }
    public void setRefundedAt(LocalDateTime refundedAt) { this.refundedAt = refundedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
