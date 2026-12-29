package com.neusoft.his.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 医生排班与号源池。剩余名额只能通过受控占号/退号变化，数据库 CHECK 保证不为负。 */
public class Schedule {

    private Long id;
    private Long doctorId;
    private Long departmentId;
    private LocalDate workDate;
    private String period;
    private Integer totalSlots;
    private Integer remainingSlots;
    private BigDecimal registrationFee;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String doctorNameZh;
    private String doctorNameEn;
    private String departmentNameZh;
    private String departmentNameEn;
    private String departmentCode;
    private Long realHospitalId;
    private Long realDepartmentId;
    private String realHospitalNameZh;
    private String realHospitalNameEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public LocalDate getWorkDate() { return workDate; }
    public void setWorkDate(LocalDate workDate) { this.workDate = workDate; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public Integer getTotalSlots() { return totalSlots; }
    public void setTotalSlots(Integer totalSlots) { this.totalSlots = totalSlots; }
    public Integer getRemainingSlots() { return remainingSlots; }
    public void setRemainingSlots(Integer remainingSlots) { this.remainingSlots = remainingSlots; }
    public BigDecimal getRegistrationFee() { return registrationFee; }
    public void setRegistrationFee(BigDecimal registrationFee) { this.registrationFee = registrationFee; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getDoctorNameZh() { return doctorNameZh; }
    public void setDoctorNameZh(String doctorNameZh) { this.doctorNameZh = doctorNameZh; }
    public String getDoctorNameEn() { return doctorNameEn; }
    public void setDoctorNameEn(String doctorNameEn) { this.doctorNameEn = doctorNameEn; }
    public String getDepartmentNameZh() { return departmentNameZh; }
    public void setDepartmentNameZh(String departmentNameZh) { this.departmentNameZh = departmentNameZh; }
    public String getDepartmentNameEn() { return departmentNameEn; }
    public void setDepartmentNameEn(String departmentNameEn) { this.departmentNameEn = departmentNameEn; }
    public String getDepartmentCode() { return departmentCode; }
    public void setDepartmentCode(String departmentCode) { this.departmentCode = departmentCode; }
    public Long getRealHospitalId() { return realHospitalId; }
    public void setRealHospitalId(Long realHospitalId) { this.realHospitalId = realHospitalId; }
    public Long getRealDepartmentId() { return realDepartmentId; }
    public void setRealDepartmentId(Long realDepartmentId) { this.realDepartmentId = realDepartmentId; }
    public String getRealHospitalNameZh() { return realHospitalNameZh; }
    public void setRealHospitalNameZh(String realHospitalNameZh) { this.realHospitalNameZh = realHospitalNameZh; }
    public String getRealHospitalNameEn() { return realHospitalNameEn; }
    public void setRealHospitalNameEn(String realHospitalNameEn) { this.realHospitalNameEn = realHospitalNameEn; }
}
