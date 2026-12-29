package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** 危急结果返回开单医生确认处置的待办。 */
public class TechReportAlert {
    private Long id;
    private Long reportId;
    private Long techOrderId;
    private Long orderedDoctorId;
    private String status;
    private String disposition;
    private Long acknowledgedBy;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public Long getTechOrderId() { return techOrderId; }
    public void setTechOrderId(Long techOrderId) { this.techOrderId = techOrderId; }
    public Long getOrderedDoctorId() { return orderedDoctorId; }
    public void setOrderedDoctorId(Long orderedDoctorId) { this.orderedDoctorId = orderedDoctorId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDisposition() { return disposition; }
    public void setDisposition(String disposition) { this.disposition = disposition; }
    public Long getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(Long acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
    public LocalDateTime getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
