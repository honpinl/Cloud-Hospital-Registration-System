package com.neusoft.his.vo;

import java.math.BigDecimal;

/** 处方明细展示对象（附当前库存与药品单位，供发药前核对）。 */
public class PrescriptionItemVO {
    private Long id;
    private Long prescriptionId;
    private Long drugId;
    private String drugCode;
    private String drugName;
    private String drugUnit;
    private Integer currentStock;
    private boolean drugEnabled;
    private String drugNameSnapshot;
    private String specSnapshot;
    private BigDecimal unitPriceSnapshot;
    private Integer quantity;
    private String usageMethod;
    private String dosage;
    private String frequency;
    private Integer days;
    private BigDecimal amount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPrescriptionId() { return prescriptionId; }
    public void setPrescriptionId(Long prescriptionId) { this.prescriptionId = prescriptionId; }
    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugCode() { return drugCode; }
    public void setDrugCode(String drugCode) { this.drugCode = drugCode; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public String getDrugUnit() { return drugUnit; }
    public void setDrugUnit(String drugUnit) { this.drugUnit = drugUnit; }
    public Integer getCurrentStock() { return currentStock; }
    public void setCurrentStock(Integer currentStock) { this.currentStock = currentStock; }
    public boolean isDrugEnabled() { return drugEnabled; }
    public void setDrugEnabled(boolean drugEnabled) { this.drugEnabled = drugEnabled; }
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
}
