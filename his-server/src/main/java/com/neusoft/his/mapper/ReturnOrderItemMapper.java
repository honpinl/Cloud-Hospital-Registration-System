package com.neusoft.his.mapper;

import com.neusoft.his.domain.ReturnOrderItem;
import com.neusoft.his.vo.ReturnOrderItemVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ReturnOrderItemMapper {
    int insert(ReturnOrderItem item);

    List<ReturnOrderItemVO> listVoByReturnOrderId(@Param("returnOrderId") Long returnOrderId);
}
