package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.TechOrderType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * 医技项目目录（检查/检验/处置三类共用）。
 * 编码沿用正式种子格式：CHECK-... / LAB-... / TREAT-...；字段合法性由 validate() 统一保证。
 */
public class TechItem {

    private static final Pattern ITEM_CODE_PATTERN = Pattern.compile("^(CHECK|LAB|TREAT)-[A-Z0-9]+(?:-[A-Z0-9]+)*$");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}]");

    private Long id;
    private String itemCode;
    private TechOrderType techType;
    private Long departmentId;
    private String nameZh;
    private String nameEn;
    private BigDecimal unitPrice;
    private boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public void validate() {
        if (itemCode == null || itemCode.length() > 30 || !ITEM_CODE_PATTERN.matcher(itemCode).matches()) {
            throw BusinessException.badRequest("tech.item.code_invalid");
        }
        if (techType == null) {
            throw BusinessException.badRequest("tech.item.type_required");
        }
        if (departmentId == null) {
            throw BusinessException.badRequest("tech.item.department_required");
        }
        if (nameZh == null || nameZh.isBlank() || nameZh.length() > 100) {
            throw BusinessException.badRequest("tech.item.name_zh_invalid");
        }
        if (nameEn == null || nameEn.isBlank() || nameEn.length() > 150) {
            throw BusinessException.badRequest("tech.item.name_en_invalid");
        }
        if (CONTROL_CHARS.matcher(nameZh).find() || CONTROL_CHARS.matcher(nameEn).find()) {
            throw BusinessException.badRequest("tech.item.name_invalid");
        }
        if (unitPrice == null || unitPrice.signum() < 0 || unitPrice.stripTrailingZeros().scale() > 2) {
            throw BusinessException.badRequest("tech.item.price_invalid");
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public TechOrderType getTechType() { return techType; }
    public void setTechType(TechOrderType techType) { this.techType = techType; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
