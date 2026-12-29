package com.neusoft.his.mapper;

import com.neusoft.his.domain.PatientPriorityApplication;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PatientPriorityMapper {
    int insert(PatientPriorityApplication application);
    PatientPriorityApplication selectById(@Param("id") Long id);
    PatientPriorityApplication selectByIdForUpdate(@Param("id") Long id);
    PatientPriorityApplication selectActiveByPatientId(@Param("patientId") Long patientId);
    List<PatientPriorityApplication> listByPatientId(@Param("patientId") Long patientId);
    int replaceActive(@Param("patientId") Long patientId, @Param("endedAt") LocalDateTime endedAt);
    int withdraw(@Param("id") Long id, @Param("patientId") Long patientId, @Param("endedAt") LocalDateTime endedAt);
    int insertEvent(@Param("applicationId") Long applicationId, @Param("patientId") Long patientId,
                    @Param("action") String action, @Param("fromStatus") String fromStatus,
                    @Param("toStatus") String toStatus, @Param("actorAccountId") Long actorAccountId,
                    @Param("note") String note);
}
