package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 药品目录与当前库存（药房药库域）。
 * AP-01 未确认前药品目录只读（无新增/改价/停用写接口），库存数量只允许通过发药、退药核收、入库、库存调整迁移。
 */
public class Drug {
    private Long id;
    private String drugCode;
    private String nameZh;
    private String nameEn;
    private String spec;
    private String unit;
    private BigDecimal unitPrice;
    private Integer stockQuantity;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 发药前校验：停用药品不可发药。 */
    public boolean isDispensable() {
        return Boolean.TRUE.equals(enabled);
    }

    /** 发药出库（FR-32）：扣减后库存不得为负；不足时抛出业务拒绝，由调用方保证整单不扣减。 */
    public void deduct(int quantity) {
        if (quantity <= 0) {
            throw BusinessException.badRequest("pharmacy.dispense.stockShortage", nameZh);
        }
        if (stockQuantity == null || stockQuantity < quantity) {
            throw BusinessException.badRequest("pharmacy.dispense.stockShortage", nameZh);
        }
        this.stockQuantity = stockQuantity - quantity;
    }

    /** 退药核收回补（BR-08）或入库（FR-33）：只增不减。 */
    public void increase(int quantity) {
        if (quantity <= 0) {
            throw BusinessException.badRequest("pharmacy.stock.quantityInvalid");
        }
        this.stockQuantity = (stockQuantity == null ? 0 : stockQuantity) + quantity;
    }

    /** 库存调整（FR-33）：调整后库存不得为负，拒绝整笔调整。 */
    public void adjustTo(int targetQuantity) {
        if (targetQuantity < 0) {
            throw BusinessException.badRequest("pharmacy.stock.adjustNegative", targetQuantity);
        }
        this.stockQuantity = targetQuantity;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDrugCode() { return drugCode; }
    public void setDrugCode(String drugCode) { this.drugCode = drugCode; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public String getSpec() { return spec; }
    public void setSpec(String spec) { this.spec = spec; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public Integer getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
