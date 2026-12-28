package com.neusoft.his.vo;

import java.math.BigDecimal;
import java.util.List;

public record SettlementVO(Long id, String settlementNo, Long registrationId, String registrationNo, String patientName, String sourceType, Long sourceId, String sourceNo, String sourceStatus, String sourceSummary, BigDecimal receivableAmount, BigDecimal paidAmount, BigDecimal refundedAmount, String status, String selectedPaymentMethod, String paymentMethod, String paymentMethodChangedReason, String paidAt, String refundedAt, String refundReason, String createdAt, String receiptNo, String receiptType, String receiptStatus, List<ChargeItemVO> items, List<ReceiptVO> receipts, boolean canPay, boolean canRefund, String refundBlockedReason, Long returnOrderId, String cancelReason, String cancelledAt) {
}
