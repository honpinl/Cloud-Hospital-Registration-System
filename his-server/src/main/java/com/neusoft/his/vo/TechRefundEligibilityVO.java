package com.neusoft.his.vo;

import java.math.BigDecimal;

/**
 * 医技退费资格校验结果（供收费员退费 UI / 验收脚本使用）。
 * reasonCode：ELIGIBLE / NOT_PAID / STARTED_EXECUTION / COMPLETED / REFUNDED / VOIDED。
 */
public record TechRefundEligibilityVO(
        Long techOrderId,
        String orderNo,
        boolean refundable,
        boolean requiresNotice,
        String reasonCode,
        String reasonZh,
        String reasonEn,
        String status,
        String startedAt,
        BigDecimal totalAmount
) {
}
