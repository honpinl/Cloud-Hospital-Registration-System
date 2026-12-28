package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** 员工账号。一个账号只绑定一个角色和一个所属科室（ROOT 科室可为空）。 */
public class StaffAccount {

    private Long id;
    private String staffNo;
    private String loginName;
    private String passwordHash;
    private String nameZh;
    private String nameEn;
    private Long roleId;
    private Long departmentId;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String roleCode;
    private String roleNameZh;
    private String roleNameEn;
    private String menuCodes;
    private String departmentNameZh;
    private String departmentNameEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getStaffNo() { return staffNo; }
    public void setStaffNo(String staffNo) { this.staffNo = staffNo; }
    public String getLoginName() { return loginName; }
    public void setLoginName(String loginName) { this.loginName = loginName; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public Long getRoleId() { return roleId; }
    public void setRoleId(Long roleId) { this.roleId = roleId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public String getRoleNameZh() { return roleNameZh; }
    public void setRoleNameZh(String roleNameZh) { this.roleNameZh = roleNameZh; }
    public String getRoleNameEn() { return roleNameEn; }
    public void setRoleNameEn(String roleNameEn) { this.roleNameEn = roleNameEn; }
    public String getMenuCodes() { return menuCodes; }
    public void setMenuCodes(String menuCodes) { this.menuCodes = menuCodes; }
    public String getDepartmentNameZh() { return departmentNameZh; }
    public void setDepartmentNameZh(String departmentNameZh) { this.departmentNameZh = departmentNameZh; }
    public String getDepartmentNameEn() { return departmentNameEn; }
    public void setDepartmentNameEn(String departmentNameEn) { this.departmentNameEn = departmentNameEn; }
}
