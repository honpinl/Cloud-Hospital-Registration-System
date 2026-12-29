package com.neusoft.his.common.enums;

public enum PaymentMethod {
    SIMULATED_CASH,
    SIMULATED_ONLINE,
    /** P1-A：医保卡（纯教学演示）。必须由收费员完成模拟读卡并取得一次性授权后才可收费；不连接真实医保。 */
    MEDICAL_INSURANCE_CARD_DEMO;

    /** P1-A 支付口径：模拟现金、模拟线上、医保卡（演示）。 */
    public boolean isAvailableNow() {
        return this == SIMULATED_CASH || this == SIMULATED_ONLINE || this == MEDICAL_INSURANCE_CARD_DEMO;
    }
}
