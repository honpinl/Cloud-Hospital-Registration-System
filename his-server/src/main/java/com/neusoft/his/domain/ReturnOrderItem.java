package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** 退药明细（V1 整张处方退药，数量等于原处方明细数量）。 */
public class ReturnOrderItem {
    private Long id;
    private Long returnOrderId;
    private Long drugId;
    private String drugNameSnapshot;
    private Integer quantity;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getReturnOrderId() { return returnOrderId; }
    public void setReturnOrderId(Long returnOrderId) { this.returnOrderId = returnOrderId; }
    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugNameSnapshot() { return drugNameSnapshot; }
    public void setDrugNameSnapshot(String drugNameSnapshot) { this.drugNameSnapshot = drugNameSnapshot; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
