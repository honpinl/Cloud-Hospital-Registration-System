package com.neusoft.his.mapper;

import com.neusoft.his.domain.TechOrderItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TechOrderItemMapper {
    int batchInsert(@Param("items") List<TechOrderItem> items);
    List<TechOrderItem> listByOrderId(@Param("techOrderId") Long techOrderId);
}
