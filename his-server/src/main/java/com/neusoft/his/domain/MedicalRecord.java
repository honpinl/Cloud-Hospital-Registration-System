package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** 门诊病历：与挂号单一对一，保存门诊医生录入的正式内容。 */
public class MedicalRecord {
    private Long id;
    private Long registrationId;
    private Long doctorId;
    private String chiefComplaint;
    private String presentIllness;
    private String pastHistory;
    private String preliminaryDiagnosis;
    private String finalDiagnosis;
    private String doctorAdvice;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 就诊中由接诊医生修改正式病历内容；是否允许修改由应用服务按诊次状态守卫。 */
    public void reviseContent(String chiefComplaint, String presentIllness, String pastHistory,
                              String preliminaryDiagnosis, String finalDiagnosis, String doctorAdvice) {
        this.chiefComplaint = chiefComplaint;
        this.presentIllness = presentIllness;
        this.pastHistory = pastHistory;
        this.preliminaryDiagnosis = preliminaryDiagnosis;
        this.finalDiagnosis = finalDiagnosis;
        this.doctorAdvice = doctorAdvice;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public String getChiefComplaint() { return chiefComplaint; }
    public void setChiefComplaint(String chiefComplaint) { this.chiefComplaint = chiefComplaint; }
    public String getPresentIllness() { return presentIllness; }
    public void setPresentIllness(String presentIllness) { this.presentIllness = presentIllness; }
    public String getPastHistory() { return pastHistory; }
    public void setPastHistory(String pastHistory) { this.pastHistory = pastHistory; }
    public String getPreliminaryDiagnosis() { return preliminaryDiagnosis; }
    public void setPreliminaryDiagnosis(String preliminaryDiagnosis) { this.preliminaryDiagnosis = preliminaryDiagnosis; }
    public String getFinalDiagnosis() { return finalDiagnosis; }
    public void setFinalDiagnosis(String finalDiagnosis) { this.finalDiagnosis = finalDiagnosis; }
    public String getDoctorAdvice() { return doctorAdvice; }
    public void setDoctorAdvice(String doctorAdvice) { this.doctorAdvice = doctorAdvice; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
