package com.neusoft.his.vo;

import java.math.BigDecimal;

/** 医生工作台待诊/就诊中/已完成诊次视图；仅含脱敏患者标识字段。 */
public record OutpatientVisitVO(Long registrationId, String registrationNo,
                                Long patientId, String patientNo, String patientName,
                                String maskedDocumentNo, String maskedPhone,
                                Long scheduleId, Long departmentId, String departmentNameZh, String departmentNameEn,
                                Long doctorId, String doctorNameZh, String doctorNameEn,
                                String workDate, String period, String queueNo, boolean queueVoided,
                                String channel, String status, BigDecimal registrationFee,
                                String paidAt, String createdAt, String updatedAt) {
}
