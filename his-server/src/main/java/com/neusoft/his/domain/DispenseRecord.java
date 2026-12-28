package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** 发药记录（FR-32）：一张处方仅一条发药记录（uk_dispense_prescription 兜底）。 */
public class DispenseRecord {
    private Long id;
    private String dispenseNo;
    private Long prescriptionId;
    private Long pharmacistId;
    private LocalDateTime dispensedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDispenseNo() { return dispenseNo; }
    public void setDispenseNo(String dispenseNo) { this.dispenseNo = dispenseNo; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public Long getPharmacistId() { return pharmacistId; }
    public void setPharmacistId(Long pharmacistId) { this.pharmacistId = pharmacistId; }
    public LocalDateTime getDispensedAt() { return dispensedAt; }
    public void setDispensedAt(LocalDateTime dispensedAt) { this.dispensedAt = dispensedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
