package com.neusoft.his.dto;

import java.math.BigDecimal;

/**
 * 药品目录维护（AP-01 已确认归药房管理员 PHARMACIST）：
 * 新增时需 drugCode/nameZh/spec/unit/unitPrice；修改时 drugCode 不可变，enabled 可控制启停。
 * 目录维护只改目录，不改库存、不写库存流水、不影响历史单据价格快照。
 */
public record DrugCatalogCommand(
        String drugCode,
        String nameZh,
        String nameEn,
        String spec,
        String unit,
        BigDecimal unitPrice,
        Boolean enabled) {
}
