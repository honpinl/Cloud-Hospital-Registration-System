package com.neusoft.his.domain;

import java.time.LocalDateTime;

public class PrescriptionGuidance {
    private Long id;
    private Long prescriptionId;
    private Long reviewId;
    private String templateVersion;
    private String guidanceJson;
    private LocalDateTime publishedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public Long getReviewId() { return reviewId; }
    public void setReviewId(Long reviewId) { this.reviewId = reviewId; }
    public String getTemplateVersion() { return templateVersion; }
    public void setTemplateVersion(String templateVersion) { this.templateVersion = templateVersion; }
    public String getGuidanceJson() { return guidanceJson; }
    public void setGuidanceJson(String guidanceJson) { this.guidanceJson = guidanceJson; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
}
