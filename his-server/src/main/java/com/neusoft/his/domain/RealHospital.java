package com.neusoft.his.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 龙泉驿区真实医院参考（二乙及以上）。医院信息为官网公开资料，预约号源由教学模拟挂号科室承载。 */
public class RealHospital {

    private Long id;
    private String hospitalCode;
    private String nameZh;
    private String nameEn;
    private String gradeCode;
    private String gradeLabelZh;
    private String gradeLabelEn;
    private String district;
    private String addressZh;
    private String addressEn;
    private String phone;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String officialWebsite;
    private String sourceUrl;
    private String sourceName;
    private LocalDate verifiedAt;
    private String introZh;
    private String introEn;
    private Integer displayOrder;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer departmentCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getHospitalCode() { return hospitalCode; }
    public void setHospitalCode(String hospitalCode) { this.hospitalCode = hospitalCode; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public String getGradeCode() { return gradeCode; }
    public void setGradeCode(String gradeCode) { this.gradeCode = gradeCode; }
    public String getGradeLabelZh() { return gradeLabelZh; }
    public void setGradeLabelZh(String gradeLabelZh) { this.gradeLabelZh = gradeLabelZh; }
    public String getGradeLabelEn() { return gradeLabelEn; }
    public void setGradeLabelEn(String gradeLabelEn) { this.gradeLabelEn = gradeLabelEn; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getAddressZh() { return addressZh; }
    public void setAddressZh(String addressZh) { this.addressZh = addressZh; }
    public String getAddressEn() { return addressEn; }
    public void setAddressEn(String addressEn) { this.addressEn = addressEn; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public String getOfficialWebsite() { return officialWebsite; }
    public void setOfficialWebsite(String officialWebsite) { this.officialWebsite = officialWebsite; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public LocalDate getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDate verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getIntroZh() { return introZh; }
    public void setIntroZh(String introZh) { this.introZh = introZh; }
    public String getIntroEn() { return introEn; }
    public void setIntroEn(String introEn) { this.introEn = introEn; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getDepartmentCount() { return departmentCount; }
    public void setDepartmentCount(Integer departmentCount) { this.departmentCount = departmentCount; }
}
