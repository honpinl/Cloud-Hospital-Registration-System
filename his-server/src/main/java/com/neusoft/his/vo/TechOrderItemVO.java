package com.neusoft.his.vo;

import java.math.BigDecimal;

/** 医技申请明细展示对象（名称、价格均为开单时快照）。 */
public record TechOrderItemVO(
        Long id,
        Long techOrderId,
        Long techItemId,
        String itemNameSnapshot,
        BigDecimal unitPriceSnapshot,
        Integer quantity,
        BigDecimal amount
) {
}
