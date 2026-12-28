package com.neusoft.his.domain;

import com.neusoft.his.common.enums.StockFlowType;

import java.time.LocalDateTime;

/** 库存流水（只追加）：入库、发药出库、退药回补、库存调增/调减均逐笔记录，after = before + change。 */
public class StockFlow {
    private Long id;
    private Long drugId;
    private StockFlowType flowType;
    private Integer quantityChange;
    private Integer beforeQuantity;
    private Integer afterQuantity;
    private String businessType;
    private Long businessId;
    private Long operatorId;
    private LocalDateTime occurredAt;
    private String remark;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public StockFlowType getFlowType() { return flowType; }
    public void setFlowType(StockFlowType flowType) { this.flowType = flowType; }
    public Integer getQuantityChange() { return quantityChange; }
    public void setQuantityChange(Integer quantityChange) { this.quantityChange = quantityChange; }
    public Integer getBeforeQuantity() { return beforeQuantity; }
    public void setBeforeQuantity(Integer beforeQuantity) { this.beforeQuantity = beforeQuantity; }
    public Integer getAfterQuantity() { return afterQuantity; }
    public void setAfterQuantity(Integer afterQuantity) { this.afterQuantity = afterQuantity; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
