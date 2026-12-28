package com.neusoft.his.vo;

/** 退药明细展示对象（规格、单位取自当前药品目录，仅用于展示）。 */
public class ReturnOrderItemVO {
    private Long id;
    private Long returnOrderId;
    private Long drugId;
    private String drugNameSnapshot;
    private String drugSpec;
    private String drugUnit;
    private Integer quantity;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getReturnOrderId() { return returnOrderId; }
    public void setReturnOrderId(Long returnOrderId) { this.returnOrderId = returnOrderId; }
    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugNameSnapshot() { return drugNameSnapshot; }
    public void setDrugNameSnapshot(String drugNameSnapshot) { this.drugNameSnapshot = drugNameSnapshot; }
    public String getDrugSpec() { return drugSpec; }
    public void setDrugSpec(String drugSpec) { this.drugSpec = drugSpec; }
    public String getDrugUnit() { return drugUnit; }
    public void setDrugUnit(String drugUnit) { this.drugUnit = drugUnit; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
