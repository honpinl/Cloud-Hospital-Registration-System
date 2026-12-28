package com.neusoft.his.mapper;

import com.neusoft.his.domain.BusinessLog;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface BusinessLogMapper {
    int insert(BusinessLog log);
    List<BusinessLog> list(@Param("businessType") String businessType,
                           @Param("businessId") Long businessId,
                           @Param("registrationId") Long registrationId,
                           @Param("keyword") String keyword,
                           @Param("offset") int offset,
                           @Param("limit") int limit);
    long count(@Param("businessType") String businessType,
               @Param("businessId") Long businessId,
               @Param("registrationId") Long registrationId,
               @Param("keyword") String keyword);
}
