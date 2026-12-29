package com.neusoft.his.vo;

import java.math.BigDecimal;

public record RefundExceptionVO(Long id, String exceptionNo, Long settlementId, String settlementNo,
                                String patientName, BigDecimal refundedAmount, String refundedAt,
                                String paymentMethod, String reason, String status, String reviewResult,
                                String reviewNote, String reviewedAt, String createdAt) {
}
