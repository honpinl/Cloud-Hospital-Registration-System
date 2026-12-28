package com.neusoft.his.dto;

/** 门诊医生结束本人接诊中的本次就诊。 */
public record CompleteConsultationCommand(Long registrationId) {
}
