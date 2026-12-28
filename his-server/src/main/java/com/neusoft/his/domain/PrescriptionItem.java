package com.neusoft.his.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 处方明细（药房发药/退药核收按处方明细整单处理，V1 不支持部分退药）。 */
public class PrescriptionItem {
    private Long id;
    private Long prescriptionId;
    private Long drugId;
    private String drugNameSnapshot;
    private String specSnapshot;
    private BigDecimal unitPriceSnapshot;
    private Integer quantity;
    private String usageMethod;
    private String dosage;
    private String frequency;
    private Integer days;
    private BigDecimal amount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugNameSnapshot() { return drugNameSnapshot; }
    public void setDrugNameSnapshot(String drugNameSnapshot) { this.drugNameSnapshot = drugNameSnapshot; }
    public String getSpecSnapshot() { return specSnapshot; }
    public void setSpecSnapshot(String specSnapshot) { this.specSnapshot = specSnapshot; }
    public BigDecimal getUnitPriceSnapshot() { return unitPriceSnapshot; }
    public void setUnitPriceSnapshot(BigDecimal unitPriceSnapshot) { this.unitPriceSnapshot = unitPriceSnapshot; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public String getUsageMethod() { return usageMethod; }
    public void setUsageMethod(String usageMethod) { this.usageMethod = usageMethod; }
    public String getDosage() { return dosage; }
    public void setDosage(String dosage) { this.dosage = dosage; }
    public String getFrequency() { return frequency; }
    public void setFrequency(String frequency) { this.frequency = frequency; }
    public Integer getDays() { return days; }
    public void setDays(Integer days) { this.days = days; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
