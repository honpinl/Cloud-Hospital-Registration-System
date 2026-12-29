package com.neusoft.his.domain;

import java.time.LocalDateTime;

/** 科室主数据。 */
public class Department {

    private Long id;
    private String deptCode;
    private String deptType;
    private Long specialtyId;
    private Long realHospitalId;
    private Long realDepartmentId;
    private String nameZh;
    private String nameEn;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    // 查询展示字段（关联 real_hospital_department）
    private String categoryZh;
    private String categoryEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDeptCode() { return deptCode; }
    public void setDeptCode(String deptCode) { this.deptCode = deptCode; }
    public String getDeptType() { return deptType; }
    public void setDeptType(String deptType) { this.deptType = deptType; }
    public Long getSpecialtyId() { return specialtyId; }
    public void setSpecialtyId(Long specialtyId) { this.specialtyId = specialtyId; }
    public Long getRealHospitalId() { return realHospitalId; }
    public void setRealHospitalId(Long realHospitalId) { this.realHospitalId = realHospitalId; }
    public Long getRealDepartmentId() { return realDepartmentId; }
    public void setRealDepartmentId(Long realDepartmentId) { this.realDepartmentId = realDepartmentId; }
    public String getCategoryZh() { return categoryZh; }
    public void setCategoryZh(String categoryZh) { this.categoryZh = categoryZh; }
    public String getCategoryEn() { return categoryEn; }
    public void setCategoryEn(String categoryEn) { this.categoryEn = categoryEn; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
