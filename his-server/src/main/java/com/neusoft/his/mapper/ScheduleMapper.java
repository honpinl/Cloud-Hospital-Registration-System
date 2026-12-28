package com.neusoft.his.mapper;

import com.neusoft.his.domain.Schedule;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface ScheduleMapper {
    List<Schedule> listAvailable(@Param("departmentId") Long departmentId,
                                 @Param("doctorId") Long doctorId,
                                 @Param("workDate") LocalDate workDate,
                                 @Param("period") String period);
    Schedule selectById(@Param("id") Long id);
    Schedule selectByIdForUpdate(@Param("id") Long id);
    int decrementSlot(@Param("id") Long id);
    int incrementSlot(@Param("id") Long id);
}
