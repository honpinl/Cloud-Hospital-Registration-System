package com.neusoft.his.dto;

import java.math.BigDecimal;

/** 药品入库（FR-33）：数量须为 1～99999 的正整数，必须填写入库原因/来源。 */
public record StockInboundCommand(BigDecimal quantity, String reason) {
}
