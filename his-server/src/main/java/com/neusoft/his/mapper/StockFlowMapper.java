package com.neusoft.his.mapper;

import com.neusoft.his.domain.StockFlow;
import com.neusoft.his.vo.StockFlowVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 库存流水（只追加，不提供更新/删除）。 */
public interface StockFlowMapper {
    int insert(StockFlow flow);

    List<StockFlowVO> listVo(@Param("drugId") Long drugId,
                             @Param("flowType") String flowType,
                             @Param("keyword") String keyword,
                             @Param("limit") Integer limit);
}
