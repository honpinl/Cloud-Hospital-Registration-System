package com.neusoft.his.dto;

/** 正式保存/更新门诊病历；医生身份由认证上下文取得。 */
public record SaveMedicalRecordCommand(Long registrationId,
                                       String chiefComplaint,
                                       String presentIllness,
                                       String pastHistory,
                                       String preliminaryDiagnosis,
                                       String finalDiagnosis,
                                       String doctorAdvice) {
}
