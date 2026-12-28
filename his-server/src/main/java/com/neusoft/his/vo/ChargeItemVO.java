package com.neusoft.his.vo;

import java.math.BigDecimal;

public record ChargeItemVO(Long id, String category, String itemNameSnapshot, BigDecimal unitPriceSnapshot, int quantity, BigDecimal amount) {
}
