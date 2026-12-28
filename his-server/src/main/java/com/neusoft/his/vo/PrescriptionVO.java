package com.neusoft.his.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 药房视角的处方展示对象：处方 + 患者/挂号 + 收费单 + 发药记录 + 退药单 + 明细。 */
public class PrescriptionVO {
    private Long id;
    private String prescriptionNo;
    private Long registrationId;
    private String registrationNo;
    private Long patientId;
    private String patientName;
    private String patientNo;
    private String patientGender;
    private Long doctorId;
    private String doctorName;
    private String status;
    private BigDecimal totalAmount;
    private String selectedPaymentMethod;
    private String dispensedAt;
    private String createdAt;
    private String updatedAt;

    private Long settlementId;
    private String settlementNo;
    private String settlementStatus;
    private BigDecimal paidAmount;
    private String actualPaymentMethod;
    private String paidAt;

    private Long dispenseRecordId;
    private String dispenseNo;
    private Long pharmacistId;
    private String pharmacistName;
    private String dispenseRecordAt;

    private Long returnOrderId;
    private String returnNo;
    private String returnOrderStatus;
    private String returnOrderReason;
    private String returnAcceptedAt;
    private String returnRefundedAt;

    /** 业务推导标记（服务层计算）：当前是否可发药 / 是否可核收退药。 */
    private boolean canDispense;
    private boolean canReturn;

    /**
     * 范天辰医生工作台沿用的字段：实际支付方式、收费改选原因与医生本人当前是否可作废。
     * 药房仍以 actualPaymentMethod/canDispense/canReturn 为准，本组字段不参与药房状态判断。
     */
    private String paymentMethod;
    private String paymentMethodChangedReason;
    private boolean canVoid;

    private List<PrescriptionItemVO> items = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPrescriptionNo() { return prescriptionNo; }
    public void setPrescriptionNo(String prescriptionNo) { this.prescriptionNo = prescriptionNo; }
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
    public String getRegistrationNo() { return registrationNo; }
    public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }
    public String getPatientNo() { return patientNo; }
    public void setPatientNo(String patientNo) { this.patientNo = patientNo; }
    public String getPatientGender() { return patientGender; }
    public void setPatientGender(String patientGender) { this.patientGender = patientGender; }
    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getSelectedPaymentMethod() { return selectedPaymentMethod; }
    public void setSelectedPaymentMethod(String selectedPaymentMethod) { this.selectedPaymentMethod = selectedPaymentMethod; }
    public String getDispensedAt() { return dispensedAt; }
    public void setDispensedAt(String dispensedAt) { this.dispensedAt = dispensedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Long getSettlementId() { return settlementId; }
    public void setSettlementId(Long settlementId) { this.settlementId = settlementId; }
    public String getSettlementNo() { return settlementNo; }
    public void setSettlementNo(String settlementNo) { this.settlementNo = settlementNo; }
    public String getSettlementStatus() { return settlementStatus; }
    public void setSettlementStatus(String settlementStatus) { this.settlementStatus = settlementStatus; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public String getActualPaymentMethod() { return actualPaymentMethod; }
    public void setActualPaymentMethod(String actualPaymentMethod) { this.actualPaymentMethod = actualPaymentMethod; }
    public String getPaidAt() { return paidAt; }
    public void setPaidAt(String paidAt) { this.paidAt = paidAt; }
    public Long getDispenseRecordId() { return dispenseRecordId; }
    public void setDispenseRecordId(Long dispenseRecordId) { this.dispenseRecordId = dispenseRecordId; }
    public String getDispenseNo() { return dispenseNo; }
    public void setDispenseNo(String dispenseNo) { this.dispenseNo = dispenseNo; }
    public Long getPharmacistId() { return pharmacistId; }
    public void setPharmacistId(Long pharmacistId) { this.pharmacistId = pharmacistId; }
    public String getPharmacistName() { return pharmacistName; }
    public void setPharmacistName(String pharmacistName) { this.pharmacistName = pharmacistName; }
    public String getDispenseRecordAt() { return dispenseRecordAt; }
    public void setDispenseRecordAt(String dispenseRecordAt) { this.dispenseRecordAt = dispenseRecordAt; }
    public Long getReturnOrderId() { return returnOrderId; }
    public void setReturnOrderId(Long returnOrderId) { this.returnOrderId = returnOrderId; }
    public String getReturnNo() { return returnNo; }
    public void setReturnNo(String returnNo) { this.returnNo = returnNo; }
    public String getReturnOrderStatus() { return returnOrderStatus; }
    public void setReturnOrderStatus(String returnOrderStatus) { this.returnOrderStatus = returnOrderStatus; }
    public String getReturnOrderReason() { return returnOrderReason; }
    public void setReturnOrderReason(String returnOrderReason) { this.returnOrderReason = returnOrderReason; }
    public String getReturnAcceptedAt() { return returnAcceptedAt; }
    public void setReturnAcceptedAt(String returnAcceptedAt) { this.returnAcceptedAt = returnAcceptedAt; }
    public String getReturnRefundedAt() { return returnRefundedAt; }
    public void setReturnRefundedAt(String returnRefundedAt) { this.returnRefundedAt = returnRefundedAt; }
    public boolean isCanDispense() { return canDispense; }
    public void setCanDispense(boolean canDispense) { this.canDispense = canDispense; }
    public boolean isCanReturn() { return canReturn; }
    public void setCanReturn(boolean canReturn) { this.canReturn = canReturn; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getPaymentMethodChangedReason() { return paymentMethodChangedReason; }
    public void setPaymentMethodChangedReason(String paymentMethodChangedReason) { this.paymentMethodChangedReason = paymentMethodChangedReason; }
    public boolean isCanVoid() { return canVoid; }
    public void setCanVoid(boolean canVoid) { this.canVoid = canVoid; }
    public List<PrescriptionItemVO> getItems() { return items; }
    public void setItems(List<PrescriptionItemVO> items) { this.items = items == null ? new ArrayList<>() : items; }
}
