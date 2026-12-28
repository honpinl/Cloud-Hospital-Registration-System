package com.neusoft.his.mapper;

import com.neusoft.his.domain.ChargeItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ChargeItemMapper {
    int insert(ChargeItem item);
    List<ChargeItem> listBySettlementId(@Param("settlementId") Long settlementId);
}
