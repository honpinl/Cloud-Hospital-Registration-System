package com.neusoft.his.dto;

import com.neusoft.his.common.enums.SettlementSourceType;

import java.math.BigDecimal;
import java.util.List;

/**
 * 待收费单统一创建入参（BR-03：每张来源单据至多一张收费单）。
 * 由来源单据所属领域在落库同一事务内调用 SettlementAppService.createPendingSettlement。
 */
public record CreateSettlementCommand(SettlementSourceType sourceType,
                                      Long sourceId,
                                      Long registrationId,
                                      BigDecimal receivableAmount,
                                      List<ChargeItemCommand> items) {

    /** 收费明细快照项；金额 = 单价 × 数量，合计必须等于应收金额。 */
    public record ChargeItemCommand(String category,
                                    String itemNameSnapshot,
                                    BigDecimal unitPriceSnapshot,
                                    Integer quantity) {
    }
}
