package com.neusoft.his.mapper;

import com.neusoft.his.domain.ReturnOrder;
import com.neusoft.his.vo.ReturnOrderVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ReturnOrderMapper {
    int insert(ReturnOrder order);
    ReturnOrder selectById(@Param("id") Long id);
    ReturnOrder selectByIdForUpdate(@Param("id") Long id);
    ReturnOrder selectByPrescriptionId(@Param("prescriptionId") Long prescriptionId);
    int update(ReturnOrder order);

    List<ReturnOrderVO> listVo(@Param("status") String status, @Param("keyword") String keyword);

    ReturnOrderVO findVoById(@Param("id") Long id);
}
