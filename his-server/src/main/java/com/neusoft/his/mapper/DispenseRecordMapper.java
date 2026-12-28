package com.neusoft.his.mapper;

import com.neusoft.his.domain.DispenseRecord;
import org.apache.ibatis.annotations.Param;

public interface DispenseRecordMapper {
    int insert(DispenseRecord record);

    DispenseRecord selectById(@Param("id") Long id);

    DispenseRecord selectByPrescriptionId(@Param("prescriptionId") Long prescriptionId);
}
