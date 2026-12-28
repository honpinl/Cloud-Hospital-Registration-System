package com.neusoft.his.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 医技申请展示对象。
 * 安全约定：resultContentDraft 仅对本科室本类型医技角色返回；门诊医生查询时草稿字段恒为 null，
 * 正式 resultContent 仅在 COMPLETED 后可见。
 */
public class TechOrderVO {

    private Long id;
    private String orderNo;
    private Long registrationId;
    private String registrationNo;
    private Long patientId;
    private String patientName;
    private String patientNo;
    private String patientGender;
    private Long prescribingDoctorId;
    private String prescribingDoctorName;
    private Long executingDepartmentId;
    private String executingDepartmentName;
    private String executingDepartmentNameEn;
    private String techType;
    private String status;
    private BigDecimal totalAmount;

    private String selectedPaymentMethod;
    private Long selectedPaymentBy;
    private String selectedPaymentByName;
    private String selectedPaymentAt;

    private String startedAt;
    private Long startedBy;
    private String startedByName;

    private String resultContentDraft;
    private String draftSavedAt;
    private Long draftSavedBy;

    private String resultContent;
    private Long resultDoctorId;
    private String resultDoctorName;
    private String completedAt;

    private String voidedAt;
    private Long voidedBy;
    private String refundedAt;
    private Long refundedBy;
    private String refundReason;

    private String createdAt;
    private String updatedAt;

    private Long settlementId;
    private String settlementNo;
    private String settlementStatus;
    private String actualPaymentMethod;
    private String settlementPaidAt;

    private List<TechOrderItemVO> items = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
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
    public Long getPrescribingDoctorId() { return prescribingDoctorId; }
    public void setPrescribingDoctorId(Long prescribingDoctorId) { this.prescribingDoctorId = prescribingDoctorId; }
    public String getPrescribingDoctorName() { return prescribingDoctorName; }
    public void setPrescribingDoctorName(String prescribingDoctorName) { this.prescribingDoctorName = prescribingDoctorName; }
    public Long getExecutingDepartmentId() { return executingDepartmentId; }
    public void setExecutingDepartmentId(Long executingDepartmentId) { this.executingDepartmentId = executingDepartmentId; }
    public String getExecutingDepartmentName() { return executingDepartmentName; }
    public void setExecutingDepartmentName(String executingDepartmentName) { this.executingDepartmentName = executingDepartmentName; }
    public String getExecutingDepartmentNameEn() { return executingDepartmentNameEn; }
    public void setExecutingDepartmentNameEn(String executingDepartmentNameEn) { this.executingDepartmentNameEn = executingDepartmentNameEn; }
    public String getTechType() { return techType; }
    public void setTechType(String techType) { this.techType = techType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getSelectedPaymentMethod() { return selectedPaymentMethod; }
    public void setSelectedPaymentMethod(String selectedPaymentMethod) { this.selectedPaymentMethod = selectedPaymentMethod; }
    public Long getSelectedPaymentBy() { return selectedPaymentBy; }
    public void setSelectedPaymentBy(Long selectedPaymentBy) { this.selectedPaymentBy = selectedPaymentBy; }
    public String getSelectedPaymentByName() { return selectedPaymentByName; }
    public void setSelectedPaymentByName(String selectedPaymentByName) { this.selectedPaymentByName = selectedPaymentByName; }
    public String getSelectedPaymentAt() { return selectedPaymentAt; }
    public void setSelectedPaymentAt(String selectedPaymentAt) { this.selectedPaymentAt = selectedPaymentAt; }
    public String getStartedAt() { return startedAt; }
    public void setStartedAt(String startedAt) { this.startedAt = startedAt; }
    public Long getStartedBy() { return startedBy; }
    public void setStartedBy(Long startedBy) { this.startedBy = startedBy; }
    public String getStartedByName() { return startedByName; }
    public void setStartedByName(String startedByName) { this.startedByName = startedByName; }
    public String getResultContentDraft() { return resultContentDraft; }
    public void setResultContentDraft(String resultContentDraft) { this.resultContentDraft = resultContentDraft; }
    public String getDraftSavedAt() { return draftSavedAt; }
    public void setDraftSavedAt(String draftSavedAt) { this.draftSavedAt = draftSavedAt; }
    public Long getDraftSavedBy() { return draftSavedBy; }
    public void setDraftSavedBy(Long draftSavedBy) { this.draftSavedBy = draftSavedBy; }
    public String getResultContent() { return resultContent; }
    public void setResultContent(String resultContent) { this.resultContent = resultContent; }
    public Long getResultDoctorId() { return resultDoctorId; }
    public void setResultDoctorId(Long resultDoctorId) { this.resultDoctorId = resultDoctorId; }
    public String getResultDoctorName() { return resultDoctorName; }
    public void setResultDoctorName(String resultDoctorName) { this.resultDoctorName = resultDoctorName; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getVoidedAt() { return voidedAt; }
    public void setVoidedAt(String voidedAt) { this.voidedAt = voidedAt; }
    public Long getVoidedBy() { return voidedBy; }
    public void setVoidedBy(Long voidedBy) { this.voidedBy = voidedBy; }
    public String getRefundedAt() { return refundedAt; }
    public void setRefundedAt(String refundedAt) { this.refundedAt = refundedAt; }
    public Long getRefundedBy() { return refundedBy; }
    public void setRefundedBy(Long refundedBy) { this.refundedBy = refundedBy; }
    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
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
    public String getActualPaymentMethod() { return actualPaymentMethod; }
    public void setActualPaymentMethod(String actualPaymentMethod) { this.actualPaymentMethod = actualPaymentMethod; }
    public String getSettlementPaidAt() { return settlementPaidAt; }
    public void setSettlementPaidAt(String settlementPaidAt) { this.settlementPaidAt = settlementPaidAt; }
    public List<TechOrderItemVO> getItems() { return items; }
    public void setItems(List<TechOrderItemVO> items) { this.items = items == null ? new ArrayList<>() : items; }
}
