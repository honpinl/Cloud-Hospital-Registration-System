package com.neusoft.his.dto;

import java.math.BigDecimal;

/** 库存调整（FR-33）：signedQuantityChange 须为非零整数（盘盈为正、盘亏为负），必须填写原因。 */
public record StockAdjustCommand(BigDecimal signedQuantityChange, String reason) {
}
