package com.neusoft.his.vo;

import java.math.BigDecimal;

public record RegistrationVO(Long id, String registrationNo, Long patientId, String patientName, String patientDocumentNoMasked, String patientPhoneMasked, Long scheduleId, Long departmentId, String departmentNameZh, String departmentNameEn, Long doctorId, String doctorNameZh, String doctorNameEn, String workDate, String period, String channel, String queueNo, boolean queueVoided, String status, BigDecimal registrationFee, String language, String paidAt, String cancelledAt, String createdAt, boolean canCancel, String cancellableUntil, Long settlementId, String settlementStatus, String selectedPaymentMethod, String paymentMethod, String receiptNo) {
}
