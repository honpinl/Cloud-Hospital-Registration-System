package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** P2教学模拟优待申请：声明快照、策略快照与最终状态；无需工作人员审核。 */
public class PatientPriorityApplication {
    private Long id;
    private String applicationNo;
    private Long patientId;
    private Long applicantAccountId;
    private String policyCode;
    private String policyNameZh;
    private String policyNameEn;
    private String conditionSnapshotZh;
    private String conditionSnapshotEn;
    private String declaredStatement;
    private Boolean declarationConfirmed;
    private String approvalMode;
    private String status;
    private LocalDateTime submittedAt;
    private LocalDateTime endedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public Long getApplicantAccountId() { return applicantAccountId; }
    public void setApplicantAccountId(Long applicantAccountId) { this.applicantAccountId = applicantAccountId; }
    public String getPolicyCode() { return policyCode; }
    public void setPolicyCode(String policyCode) { this.policyCode = policyCode; }
    public String getPolicyNameZh() { return policyNameZh; }
    public void setPolicyNameZh(String policyNameZh) { this.policyNameZh = policyNameZh; }
    public String getPolicyNameEn() { return policyNameEn; }
    public void setPolicyNameEn(String policyNameEn) { this.policyNameEn = policyNameEn; }
    public String getConditionSnapshotZh() { return conditionSnapshotZh; }
    public void setConditionSnapshotZh(String conditionSnapshotZh) { this.conditionSnapshotZh = conditionSnapshotZh; }
    public String getConditionSnapshotEn() { return conditionSnapshotEn; }
    public void setConditionSnapshotEn(String conditionSnapshotEn) { this.conditionSnapshotEn = conditionSnapshotEn; }
    public String getDeclaredStatement() { return declaredStatement; }
    public void setDeclaredStatement(String declaredStatement) { this.declaredStatement = declaredStatement; }
    public Boolean getDeclarationConfirmed() { return declarationConfirmed; }
    public void setDeclarationConfirmed(Boolean declarationConfirmed) { this.declarationConfirmed = declarationConfirmed; }
    public String getApprovalMode() { return approvalMode; }
    public void setApprovalMode(String approvalMode) { this.approvalMode = approvalMode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }
}
