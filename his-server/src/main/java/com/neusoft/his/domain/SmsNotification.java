package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** P1-A：模拟短信发送记录。只保存脱敏手机号，不代表真实短信已送达。 */
public class SmsNotification {
    private Long id;
    private String notificationNo;
    private Long patientAccountId;
    private Long patientId;
    private Long registrationId;
    private String recipientPhoneMask;
    private String templateCode;
    private String language;
    private String content;
    private String status;
    private String provider;
    private Long hospitalId;
    private String hospitalNameZh;
    private String hospitalNameEn;
    private LocalDateTime simulatedSentAt;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNotificationNo() { return notificationNo; }
    public void setNotificationNo(String notificationNo) { this.notificationNo = notificationNo; }
    public Long getPatientAccountId() { return patientAccountId; }
    public void setPatientAccountId(Long patientAccountId) { this.patientAccountId = patientAccountId; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
    public String getRecipientPhoneMask() { return recipientPhoneMask; }
    public void setRecipientPhoneMask(String recipientPhoneMask) { this.recipientPhoneMask = recipientPhoneMask; }
    public String getTemplateCode() { return templateCode; }
    public void setTemplateCode(String templateCode) { this.templateCode = templateCode; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public Long getHospitalId() { return hospitalId; }
    public void setHospitalId(Long hospitalId) { this.hospitalId = hospitalId; }
    public String getHospitalNameZh() { return hospitalNameZh; }
    public void setHospitalNameZh(String hospitalNameZh) { this.hospitalNameZh = hospitalNameZh; }
    public String getHospitalNameEn() { return hospitalNameEn; }
    public void setHospitalNameEn(String hospitalNameEn) { this.hospitalNameEn = hospitalNameEn; }
    public LocalDateTime getSimulatedSentAt() { return simulatedSentAt; }
    public void setSimulatedSentAt(LocalDateTime simulatedSentAt) { this.simulatedSentAt = simulatedSentAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
