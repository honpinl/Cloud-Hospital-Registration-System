package com.neusoft.his.dto;

import com.neusoft.his.common.enums.PaymentMethod;

/**
 * demoMedicalCardToken 仅在使用“医保卡（演示）”作为实际收费方式时必填：来自收费员的成功模拟读卡，
 * 一次性、120秒有效、绑定同一收费员。现金/模拟线上忽略该字段。
 */
public record PaySettlementCommand(PaymentMethod paymentMethod, String changeReason, Boolean patientConfirmedChange,
                                   String demoMedicalCardToken) {
}
