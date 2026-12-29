package com.neusoft.his.vo;

import java.math.BigDecimal;

public record ScheduleVO(Long id, Long doctorId, String doctorNameZh, String doctorNameEn, Long departmentId,
                         String departmentNameZh, String departmentNameEn, String workDate, String period,
                         int totalSlots, int remainingSlots, BigDecimal registrationFee, boolean enabled,
                         Long realHospitalId, Long realDepartmentId, String realHospitalNameZh, String realHospitalNameEn) {
}
