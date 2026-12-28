package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** 公众账号展示偏好。 */
public class UserPreference {

    private Long id;
    private Long patientAccountId;
    private String language;
    private String theme;
    private String fontSize;
    private Boolean elderlyMode;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPatientAccountId() { return patientAccountId; }
    public void setPatientAccountId(Long patientAccountId) { this.patientAccountId = patientAccountId; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }
    public String getFontSize() { return fontSize; }
    public void setFontSize(String fontSize) { this.fontSize = fontSize; }
    public Boolean getElderlyMode() { return elderlyMode; }
    public void setElderlyMode(Boolean elderlyMode) { this.elderlyMode = elderlyMode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
