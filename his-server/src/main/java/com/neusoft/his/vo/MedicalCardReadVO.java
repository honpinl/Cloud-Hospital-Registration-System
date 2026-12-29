package com.neusoft.his.vo;

/** 医保卡模拟读卡结果；成功才发一次性、短期、绑定收费员的内存授权令牌。 */
public record MedicalCardReadVO(boolean demo, boolean success, String scenario, String cardLabelZh, String cardLabelEn,
                                String maskedCardNo, String authorizationToken, String messageKey, String expiresAt) {
}
