package com.neusoft.his.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 退药单展示对象（药房核收生成 WAIT_REFUND；收费员完成联动退费后 COMPLETED）。 */
public class ReturnOrderVO {
    private Long id;
    private String returnNo;
    private Long dispenseRecordId;
    private String dispenseNo;
    private Long prescriptionId;
    private String prescriptionNo;
    private Long settlementId;
    private String settlementNo;
    private String settlementStatus;
    private BigDecimal paidAmount;
    private Long registrationId;
    private String registrationNo;
    private Long patientId;
    private String patientName;
    private Long pharmacistId;
    private String pharmacistName;
    private String status;
    private String reason;
    private String acceptedAt;
    private String refundedAt;
    private String refundedByName;
    private String createdAt;
    private String updatedAt;

    private List<ReturnOrderItemVO> items = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getReturnNo() { return returnNo; }
    public void setReturnNo(String returnNo) { this.returnNo = returnNo; }
    public Long getDispenseRecordId() { return dispenseRecordId; }
    public void setDispenseRecordId(Long dispenseRecordId) { this.dispenseRecordId = dispenseRecordId; }
    public String getDispenseNo() { return dispenseNo; }
    public void setDispenseNo(String dispenseNo) { this.dispenseNo = dispenseNo; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public String getPrescriptionNo() { return prescriptionNo; }
    public void setPrescriptionNo(String prescriptionNo) { this.prescriptionNo = prescriptionNo; }
    public Long getSettlementId() { return settlementId; }
    public void setSettlementId(Long settlementId) { this.settlementId = settlementId; }
    public String getSettlementNo() { return settlementNo; }
    public void setSettlementNo(String settlementNo) { this.settlementNo = settlementNo; }
    public String getSettlementStatus() { return settlementStatus; }
    public void setSettlementStatus(String settlementStatus) { this.settlementStatus = settlementStatus; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
    public String getRegistrationNo() { return registrationNo; }
    public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }
    public Long getPharmacistId() { return pharmacistId; }
    public void setPharmacistId(Long pharmacistId) { this.pharmacistId = pharmacistId; }
    public String getPharmacistName() { return pharmacistName; }
    public void setPharmacistName(String pharmacistName) { this.pharmacistName = pharmacistName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(String acceptedAt) { this.acceptedAt = acceptedAt; }
    public String getRefundedAt() { return refundedAt; }
    public void setRefundedAt(String refundedAt) { this.refundedAt = refundedAt; }
    public String getRefundedByName() { return refundedByName; }
    public void setRefundedByName(String refundedByName) { this.refundedByName = refundedByName; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<ReturnOrderItemVO> getItems() { return items; }
    public void setItems(List<ReturnOrderItemVO> items) { this.items = items == null ? new ArrayList<>() : items; }
}
