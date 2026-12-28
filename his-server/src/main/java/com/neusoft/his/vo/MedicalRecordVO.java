package com.neusoft.his.vo;

/** 病历只读/编辑视图；readOnly 由诊次状态派生，客户端不得提交覆盖。 */
public record MedicalRecordVO(Long id, Long registrationId, Long doctorId,
                              String chiefComplaint, String presentIllness, String pastHistory,
                              String preliminaryDiagnosis, String finalDiagnosis, String doctorAdvice,
                              String createdAt, String updatedAt, boolean readOnly) {
}
