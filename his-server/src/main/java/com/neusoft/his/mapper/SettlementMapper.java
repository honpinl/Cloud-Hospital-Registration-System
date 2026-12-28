package com.neusoft.his.mapper;

import com.neusoft.his.domain.Settlement;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SettlementMapper {
    int insert(Settlement settlement);
    Settlement selectById(@Param("id") Long id);
    Settlement selectByIdForUpdate(@Param("id") Long id);
    Settlement selectBySource(@Param("sourceType") String sourceType, @Param("sourceId") Long sourceId);
    List<Settlement> list(@Param("status") String status,
                          @Param("sourceType") String sourceType,
                          @Param("keyword") String keyword,
                          @Param("registrationId") Long registrationId,
                          @Param("patientAccountId") Long patientAccountId);
    int update(Settlement settlement);
}
