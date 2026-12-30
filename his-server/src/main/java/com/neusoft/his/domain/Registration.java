package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.RegistrationChannel;
import com.neusoft.his.common.enums.RegistrationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 挂号单/就诊主单聚合根。状态只能通过本类业务方法迁移。
 * 状态：RESERVED -> WAIT_CONSULTATION（到院确认/缴费）；WAIT_PAY -> WAIT_CONSULTATION（挂号费支付成功）；
 * WAIT_CONSULTATION -> IN_CONSULTATION（接诊）-> COMPLETED（结束就诊）；
 * RESERVED/WAIT_CONSULTATION -> CANCELLED（退号，释放号源）。
 */
public class Registration {

    public static final int CANCEL_WINDOW_MINUTES = 5;

    private Long id;
    private String registrationNo;
    private Long patientId;
    private Long scheduleId;
    private Long departmentId;
    private Long doctorId;
    private RegistrationChannel channel;
    private String queueNo;
    private RegistrationStatus status;
    private BigDecimal registrationFee;
    private String language;
    private LocalDateTime paidAt;
    private LocalDateTime cancelledAt;
    private boolean queueVoided;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // 以下为查询展示字段（非表列）
    private String patientName;
    private String patientNo;
    private String doctorNameZh;
    private String doctorNameEn;
    private String departmentNameZh;
    private String departmentNameEn;
    private LocalDate scheduleWorkDate;
    private String schedulePeriod;
    private String patientDocumentNo;
    private String patientPhone;
    // 关联的真实医院参考（来自 department.real_hospital_id / real_department_id）
    private Long realHospitalId;
    private Long realDepartmentId;
    private String realHospitalNameZh;
    private String realHospitalNameEn;
    private String realHospitalAddressZh;
    private String realHospitalAddressEn;
    private String realHospitalPhone;
    private BigDecimal realHospitalLongitude;
    private BigDecimal realHospitalLatitude;
    private String realDepartmentNameZh;
    private String realDepartmentNameEn;
    private Boolean realDepartmentLocationPublished;
    private String realDepartmentBuildingZh;
    private String realDepartmentBuildingEn;
    private String realDepartmentFloorZh;
    private String realDepartmentFloorEn;
    private String realDepartmentAreaZh;
    private String realDepartmentAreaEn;
    private String realDepartmentLocationNoteZh;
    private String realDepartmentLocationNoteEn;
    private String realDepartmentSourceUrl;
    private LocalDate realDepartmentVerifiedAt;

    /** 挂号成功后的初始状态：窗口有费为 WAIT_PAY，窗口免费为 WAIT_CONSULTATION，线上预约为 RESERVED（不预付）。 */
    public static RegistrationStatus initialStatus(RegistrationChannel channel, BigDecimal fee) {
        if (channel == RegistrationChannel.PUBLIC_SELF_SERVICE) {
            return RegistrationStatus.RESERVED;
        }
        return fee != null && fee.compareTo(BigDecimal.ZERO) > 0
                ? RegistrationStatus.WAIT_PAY
                : RegistrationStatus.WAIT_CONSULTATION;
    }

    public boolean hasFee() {
        return registrationFee != null && registrationFee.compareTo(BigDecimal.ZERO) > 0;
    }

    /** 挂号费支付成功：WAIT_PAY / RESERVED -> WAIT_CONSULTATION。 */
    public void markPaid(LocalDateTime now) {
        if (status != RegistrationStatus.WAIT_PAY && status != RegistrationStatus.RESERVED) {
            throw BusinessException.badRequest("registration.pay.invalidStatus", status);
        }
        this.status = RegistrationStatus.WAIT_CONSULTATION;
        this.paidAt = now;
    }

    /** 免费号线上预约到院确认：RESERVED -> WAIT_CONSULTATION，无费用。 */
    public void confirmArrival(LocalDateTime now) {
        if (status != RegistrationStatus.RESERVED) {
            throw BusinessException.badRequest("registration.arrive.invalidStatus", status);
        }
        if (hasFee()) {
            throw BusinessException.badRequest("registration.arrive.feeRequired");
        }
        this.status = RegistrationStatus.WAIT_CONSULTATION;
    }

    /** 退号校验（BR-05）：待缴费不可退；已接诊/已完成/已退号不可退；仅预约日前或挂号成功后 5 分钟内可退。 */
    public boolean canCancel(LocalDate workDate, LocalDateTime now) {
        if (status != RegistrationStatus.RESERVED && status != RegistrationStatus.WAIT_CONSULTATION) {
            return false;
        }
        return now.toLocalDate().isBefore(workDate) || !now.isAfter(createdAt.plusMinutes(CANCEL_WINDOW_MINUTES));
    }

    /** 退号：迁移为 CANCELLED，作废排队号。调用方在同一事务内释放号源并按需退挂号费。 */
    public void cancel(LocalDate workDate, LocalDateTime now) {
        if (status == RegistrationStatus.WAIT_PAY) {
            throw BusinessException.badRequest("registration.cancel.pendingPay");
        }
        if (status == RegistrationStatus.CANCELLED) {
            throw BusinessException.badRequest("registration.cancel.alreadyCancelled");
        }
        if (status == RegistrationStatus.IN_CONSULTATION || status == RegistrationStatus.COMPLETED) {
            throw BusinessException.badRequest("registration.cancel.consultedOrCompleted");
        }
        if (!canCancel(workDate, now)) {
            throw BusinessException.badRequest("registration.cancel.windowExpired", CANCEL_WINDOW_MINUTES);
        }
        this.status = RegistrationStatus.CANCELLED;
        this.cancelledAt = now;
        this.queueVoided = true;
    }

    /** 接诊（门诊医生域）：WAIT_CONSULTATION -> IN_CONSULTATION，仅坐诊医生本人可接诊。 */
    public void accept(Long operatorDoctorId, LocalDateTime now) {
        if (status != RegistrationStatus.WAIT_CONSULTATION) {
            throw BusinessException.badRequest("registration.accept.invalidStatus", status);
        }
        if (operatorDoctorId == null || !operatorDoctorId.equals(doctorId)) {
            throw BusinessException.forbidden("registration.accept.notScheduledDoctor");
        }
        this.status = RegistrationStatus.IN_CONSULTATION;
    }

    /** 结束就诊：IN_CONSULTATION -> COMPLETED。 */
    public void complete(Long operatorDoctorId, LocalDateTime now) {
        if (status != RegistrationStatus.IN_CONSULTATION) {
            throw BusinessException.badRequest("registration.complete.invalidStatus", status);
        }
        if (operatorDoctorId == null || !operatorDoctorId.equals(doctorId)) {
            throw BusinessException.forbidden("registration.complete.notConsultingDoctor");
        }
        this.status = RegistrationStatus.COMPLETED;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRegistrationNo() { return registrationNo; }
    public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long scheduleId) { this.scheduleId = scheduleId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public RegistrationChannel getChannel() { return channel; }
    public void setChannel(RegistrationChannel channel) { this.channel = channel; }
    public String getQueueNo() { return queueNo; }
    public void setQueueNo(String queueNo) { this.queueNo = queueNo; }
    public RegistrationStatus getStatus() { return status; }
    public void setStatus(RegistrationStatus status) { this.status = status; }
    public BigDecimal getRegistrationFee() { return registrationFee; }
    public void setRegistrationFee(BigDecimal registrationFee) { this.registrationFee = registrationFee; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
    public boolean isQueueVoided() { return queueVoided; }
    public void setQueueVoided(boolean queueVoided) { this.queueVoided = queueVoided; }
    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }
    public String getPatientNo() { return patientNo; }
    public void setPatientNo(String patientNo) { this.patientNo = patientNo; }
    public String getDoctorNameZh() { return doctorNameZh; }
    public void setDoctorNameZh(String doctorNameZh) { this.doctorNameZh = doctorNameZh; }
    public String getDoctorNameEn() { return doctorNameEn; }
    public void setDoctorNameEn(String doctorNameEn) { this.doctorNameEn = doctorNameEn; }
    public String getDepartmentNameZh() { return departmentNameZh; }
    public void setDepartmentNameZh(String departmentNameZh) { this.departmentNameZh = departmentNameZh; }
    public String getDepartmentNameEn() { return departmentNameEn; }
    public void setDepartmentNameEn(String departmentNameEn) { this.departmentNameEn = departmentNameEn; }
    public LocalDate getScheduleWorkDate() { return scheduleWorkDate; }
    public void setScheduleWorkDate(LocalDate scheduleWorkDate) { this.scheduleWorkDate = scheduleWorkDate; }
    public String getSchedulePeriod() { return schedulePeriod; }
    public void setSchedulePeriod(String schedulePeriod) { this.schedulePeriod = schedulePeriod; }
    public String getPatientDocumentNo() { return patientDocumentNo; }
    public void setPatientDocumentNo(String patientDocumentNo) { this.patientDocumentNo = patientDocumentNo; }
    public String getPatientPhone() { return patientPhone; }
    public void setPatientPhone(String patientPhone) { this.patientPhone = patientPhone; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Long getRealHospitalId() { return realHospitalId; }
    public void setRealHospitalId(Long realHospitalId) { this.realHospitalId = realHospitalId; }
    public Long getRealDepartmentId() { return realDepartmentId; }
    public void setRealDepartmentId(Long realDepartmentId) { this.realDepartmentId = realDepartmentId; }
    public String getRealHospitalNameZh() { return realHospitalNameZh; }
    public void setRealHospitalNameZh(String realHospitalNameZh) { this.realHospitalNameZh = realHospitalNameZh; }
    public String getRealHospitalNameEn() { return realHospitalNameEn; }
    public void setRealHospitalNameEn(String realHospitalNameEn) { this.realHospitalNameEn = realHospitalNameEn; }
    public String getRealHospitalAddressZh() { return realHospitalAddressZh; }
    public void setRealHospitalAddressZh(String realHospitalAddressZh) { this.realHospitalAddressZh = realHospitalAddressZh; }
    public String getRealHospitalAddressEn() { return realHospitalAddressEn; }
    public void setRealHospitalAddressEn(String realHospitalAddressEn) { this.realHospitalAddressEn = realHospitalAddressEn; }
    public String getRealHospitalPhone() { return realHospitalPhone; }
    public void setRealHospitalPhone(String realHospitalPhone) { this.realHospitalPhone = realHospitalPhone; }
    public BigDecimal getRealHospitalLongitude() { return realHospitalLongitude; }
    public void setRealHospitalLongitude(BigDecimal realHospitalLongitude) { this.realHospitalLongitude = realHospitalLongitude; }
    public BigDecimal getRealHospitalLatitude() { return realHospitalLatitude; }
    public void setRealHospitalLatitude(BigDecimal realHospitalLatitude) { this.realHospitalLatitude = realHospitalLatitude; }
    public String getRealDepartmentNameZh() { return realDepartmentNameZh; }
    public void setRealDepartmentNameZh(String realDepartmentNameZh) { this.realDepartmentNameZh = realDepartmentNameZh; }
    public String getRealDepartmentNameEn() { return realDepartmentNameEn; }
    public void setRealDepartmentNameEn(String realDepartmentNameEn) { this.realDepartmentNameEn = realDepartmentNameEn; }
    public Boolean getRealDepartmentLocationPublished() { return realDepartmentLocationPublished; }
    public void setRealDepartmentLocationPublished(Boolean realDepartmentLocationPublished) { this.realDepartmentLocationPublished = realDepartmentLocationPublished; }
    public String getRealDepartmentBuildingZh() { return realDepartmentBuildingZh; }
    public void setRealDepartmentBuildingZh(String realDepartmentBuildingZh) { this.realDepartmentBuildingZh = realDepartmentBuildingZh; }
    public String getRealDepartmentBuildingEn() { return realDepartmentBuildingEn; }
    public void setRealDepartmentBuildingEn(String realDepartmentBuildingEn) { this.realDepartmentBuildingEn = realDepartmentBuildingEn; }
    public String getRealDepartmentFloorZh() { return realDepartmentFloorZh; }
    public void setRealDepartmentFloorZh(String realDepartmentFloorZh) { this.realDepartmentFloorZh = realDepartmentFloorZh; }
    public String getRealDepartmentFloorEn() { return realDepartmentFloorEn; }
    public void setRealDepartmentFloorEn(String realDepartmentFloorEn) { this.realDepartmentFloorEn = realDepartmentFloorEn; }
    public String getRealDepartmentAreaZh() { return realDepartmentAreaZh; }
    public void setRealDepartmentAreaZh(String realDepartmentAreaZh) { this.realDepartmentAreaZh = realDepartmentAreaZh; }
    public String getRealDepartmentAreaEn() { return realDepartmentAreaEn; }
    public void setRealDepartmentAreaEn(String realDepartmentAreaEn) { this.realDepartmentAreaEn = realDepartmentAreaEn; }
    public String getRealDepartmentLocationNoteZh() { return realDepartmentLocationNoteZh; }
    public void setRealDepartmentLocationNoteZh(String realDepartmentLocationNoteZh) { this.realDepartmentLocationNoteZh = realDepartmentLocationNoteZh; }
    public String getRealDepartmentLocationNoteEn() { return realDepartmentLocationNoteEn; }
    public void setRealDepartmentLocationNoteEn(String realDepartmentLocationNoteEn) { this.realDepartmentLocationNoteEn = realDepartmentLocationNoteEn; }
    public String getRealDepartmentSourceUrl() { return realDepartmentSourceUrl; }
    public void setRealDepartmentSourceUrl(String realDepartmentSourceUrl) { this.realDepartmentSourceUrl = realDepartmentSourceUrl; }
    public LocalDate getRealDepartmentVerifiedAt() { return realDepartmentVerifiedAt; }
    public void setRealDepartmentVerifiedAt(LocalDate realDepartmentVerifiedAt) { this.realDepartmentVerifiedAt = realDepartmentVerifiedAt; }
}
