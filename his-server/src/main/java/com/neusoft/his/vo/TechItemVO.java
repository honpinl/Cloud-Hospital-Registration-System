package com.neusoft.his.vo;

import java.math.BigDecimal;

/** 医技项目字典展示对象（启用字典对医生只读；P1-B FR-28 目录维护写接口仅 ROOT）。 */
public class TechItemVO {

    private Long id;
    private String itemCode;
    private String techType;
    private Long departmentId;
    private String departmentNameZh;
    private String departmentNameEn;
    private String nameZh;
    private String nameEn;
    private BigDecimal unitPrice;
    private boolean enabled;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getTechType() { return techType; }
    public void setTechType(String techType) { this.techType = techType; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentNameZh() { return departmentNameZh; }
    public void setDepartmentNameZh(String departmentNameZh) { this.departmentNameZh = departmentNameZh; }
    public String getDepartmentNameEn() { return departmentNameEn; }
    public void setDepartmentNameEn(String departmentNameEn) { this.departmentNameEn = departmentNameEn; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
