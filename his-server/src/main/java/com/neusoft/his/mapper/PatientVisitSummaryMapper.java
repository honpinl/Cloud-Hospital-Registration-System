package com.neusoft.his.mapper;

import com.neusoft.his.domain.PatientVisitSummary;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface PatientVisitSummaryMapper {
    int insert(PatientVisitSummary summary);
    PatientVisitSummary selectById(@Param("id") Long id);
    PatientVisitSummary selectByIdForUpdate(@Param("id") Long id);
    PatientVisitSummary selectPublishedByRegistrationId(@Param("registrationId") Long registrationId);
    PatientVisitSummary selectDraftByRegistrationId(@Param("registrationId") Long registrationId);
    Integer selectMaxVersion(@Param("registrationId") Long registrationId);
    List<PatientVisitSummary> listByRegistrationId(@Param("registrationId") Long registrationId);
    int updateDraft(PatientVisitSummary summary);
    int supersedePublished(@Param("registrationId") Long registrationId, @Param("exceptId") Long exceptId);
    int publish(PatientVisitSummary summary);
}
