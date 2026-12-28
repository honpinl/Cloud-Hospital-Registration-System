package com.neusoft.his.common.enums;

public enum PaymentMethod {
    SIMULATED_CASH,
    SIMULATED_ONLINE,
    /**
     * P1-A 预留值：医保卡演示尚未交付完整能力，当前不开放、不接收。
     * 保留枚举避免后续破坏接口类型；待负责人决定上线并完成读卡反馈后再启用。
     */
    MEDICAL_INSURANCE_CARD_DEMO;

    /** P0 当前开放范围：仅模拟现金、模拟线上。 */
    public boolean isAvailableNow() {
        return this == SIMULATED_CASH || this == SIMULATED_ONLINE;
    }
}
