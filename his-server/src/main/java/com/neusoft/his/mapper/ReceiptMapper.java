package com.neusoft.his.mapper;

import com.neusoft.his.domain.Receipt;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ReceiptMapper {
    int insert(Receipt receipt);
    Receipt selectById(@Param("id") Long id);
    List<Receipt> listBySettlementId(@Param("settlementId") Long settlementId);
    int update(Receipt receipt);
}
