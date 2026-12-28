package com.neusoft.his.vo;

public record ReceiptVO(Long id, String receiptNo, Long settlementId, String receiptType, String recipientEmailMasked, String sendStatus, String sentAt, String createdAt) {
}
