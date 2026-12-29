package com.neusoft.his.mapper;

import com.neusoft.his.domain.Schedule;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;
import java.math.BigDecimal;

public interface ScheduleMapper {
    List<Schedule> listAvailable(@Param("departmentId") Long departmentId,
                                 @Param("doctorId") Long doctorId,
                                 @Param("workDate") LocalDate workDate,
                                 @Param("period") String period,
                                 @Param("realHospitalId") Long realHospitalId);
    Schedule selectById(@Param("id") Long id);
    Schedule selectByIdForUpdate(@Param("id") Long id);
    int decrementSlot(@Param("id") Long id);
    int incrementSlot(@Param("id") Long id);
    List<Schedule> listAllForAdmin(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                   @Param("departmentId") Long departmentId, @Param("doctorId") Long doctorId,
                                   @Param("enabled") Boolean enabled);
    int countByDoctorSlot(@Param("doctorId") Long doctorId, @Param("workDate") LocalDate workDate,
                          @Param("period") String period);
    int insert(Schedule schedule);
    int updateSlots(@Param("id") Long id, @Param("totalSlots") Integer totalSlots,
                    @Param("remainingSlots") Integer remainingSlots);
    int updateEnabled(@Param("id") Long id, @Param("enabled") Boolean enabled);
}
