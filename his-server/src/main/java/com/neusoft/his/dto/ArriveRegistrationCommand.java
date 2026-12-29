package com.neusoft.his.dto;

import com.neusoft.his.common.enums.PaymentMethod;

/** 线上预约到院现场缴费使用；医保卡（演示）时必须附带成功模拟读卡取得的一次性授权令牌。 */
public record ArriveRegistrationCommand(PaymentMethod paymentMethod, String changeReason, String demoMedicalCardToken) {
}
