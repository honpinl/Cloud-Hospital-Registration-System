package com.neusoft.his.common.enums;

public enum SettlementStatus {
    WAIT_PAY,
    PAID,
    REFUNDED,
    /** 未缴费的来源单据被作废/取消后，待收费单随之取消（不生成退费、不生成凭据）。 */
    CANCELLED
}
