package com.neusoft.his.common.enums;

/**
 * RESERVED：线上预约成功占号、未生成任何线上应付款，待到院现场缴费/确认（BR-11）。
 * 其余状态沿用命名与模型约定 V1.2。
 */
public enum RegistrationStatus {
    RESERVED,
    WAIT_PAY,
    WAIT_CONSULTATION,
    IN_CONSULTATION,
    COMPLETED,
    CANCELLED
}
