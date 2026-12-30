package com.neusoft.his.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 真实医院官方公开科室及院内位置（楼栋/楼层/区域；未公开时 locationPublished=false）。 */
public class RealHospitalDepartment {

    private Long id;
    private Long hospitalId;
    private String nameZh;
    private String nameEn;
    private String categoryZh;
    private String categoryEn;
    private String buildingZh;
    private String buildingEn;
    private String floorZh;
    private String floorEn;
    private String areaZh;
    private String areaEn;
    private String locationNoteZh;
    private String locationNoteEn;
    private Boolean locationPublished;
    private String sourceUrl;
    private LocalDate verifiedAt;
    private Integer displayOrder;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** 关联的教学模拟挂号科室 ID（department.real_department_id），无关联时为 null（该科室仅作参考）。 */
    private Long bookingDepartmentId;

    public Long getBookingDepartmentId() { return bookingDepartmentId; }
    public void setBookingDepartmentId(Long bookingDepartmentId) { this.bookingDepartmentId = bookingDepartmentId; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getHospitalId() { return hospitalId; }
    public void setHospitalId(Long hospitalId) { this.hospitalId = hospitalId; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }
    public String getCategoryZh() { return categoryZh; }
    public void setCategoryZh(String categoryZh) { this.categoryZh = categoryZh; }
    public String getCategoryEn() { return categoryEn; }
    public void setCategoryEn(String categoryEn) { this.categoryEn = categoryEn; }
    public String getBuildingZh() { return buildingZh; }
    public void setBuildingZh(String buildingZh) { this.buildingZh = buildingZh; }
    public String getBuildingEn() { return buildingEn; }
    public void setBuildingEn(String buildingEn) { this.buildingEn = buildingEn; }
    public String getFloorZh() { return floorZh; }
    public void setFloorZh(String floorZh) { this.floorZh = floorZh; }
    public String getFloorEn() { return floorEn; }
    public void setFloorEn(String floorEn) { this.floorEn = floorEn; }
    public String getAreaZh() { return areaZh; }
    public void setAreaZh(String areaZh) { this.areaZh = areaZh; }
    public String getAreaEn() { return areaEn; }
    public void setAreaEn(String areaEn) { this.areaEn = areaEn; }
    public String getLocationNoteZh() { return locationNoteZh; }
    public void setLocationNoteZh(String locationNoteZh) { this.locationNoteZh = locationNoteZh; }
    public String getLocationNoteEn() { return locationNoteEn; }
    public void setLocationNoteEn(String locationNoteEn) { this.locationNoteEn = locationNoteEn; }
    public Boolean getLocationPublished() { return locationPublished; }
    public void setLocationPublished(Boolean locationPublished) { this.locationPublished = locationPublished; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public LocalDate getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDate verifiedAt) { this.verifiedAt = verifiedAt; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
