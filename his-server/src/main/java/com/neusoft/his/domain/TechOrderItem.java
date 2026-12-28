package com.neusoft.his.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 医技申请明细：保存开单时的项目名称、单价快照与数量，金额合计等于主单 totalAmount。 */
public class TechOrderItem {

    private Long id;
    private Long techOrderId;
    private Long techItemId;
    private String itemNameSnapshot;
    private BigDecimal unitPriceSnapshot;
    private Integer quantity;
    private BigDecimal amount;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTechOrderId() { return techOrderId; }
    public void setTechOrderId(Long techOrderId) { this.techOrderId = techOrderId; }
    public Long getTechItemId() { return techItemId; }
    public void setTechItemId(Long techItemId) { this.techItemId = techItemId; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public BigDecimal getUnitPriceSnapshot() { return unitPriceSnapshot; }
    public void setUnitPriceSnapshot(BigDecimal unitPriceSnapshot) { this.unitPriceSnapshot = unitPriceSnapshot; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
