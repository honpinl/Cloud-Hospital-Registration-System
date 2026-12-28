package com.neusoft.his.vo;

import java.math.BigDecimal;

public record BusinessLogVO(Long id, String businessType, Long businessId, String action, String fromStatus, String toStatus, String operatorType, Long operatorId, String operatorName, Long patientId, Long registrationId, BigDecimal amount, String reason, String remark, String occurredAt) {
}
