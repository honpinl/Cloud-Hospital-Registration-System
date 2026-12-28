package com.neusoft.his.mapper;

import com.neusoft.his.domain.Registration;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface RegistrationMapper {
    int insert(Registration registration);
    Registration selectById(@Param("id") Long id);
    Registration selectByIdForUpdate(@Param("id") Long id);
    Integer selectMaxQueueNo(@Param("scheduleId") Long scheduleId);
    List<Registration> list(@Param("patientId") Long patientId,
                            @Param("patientAccountId") Long patientAccountId,
                            @Param("status") String status,
                            @Param("channel") String channel,
                            @Param("keyword") String keyword);
    int update(Registration registration);
}
