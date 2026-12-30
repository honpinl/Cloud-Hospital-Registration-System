package com.neusoft.his.mapper;

import com.neusoft.his.domain.Patient;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface PatientMapper {
    Patient selectById(@Param("id") Long id);
    /** P2优待申请/改选/撤回按患者串行化，避免同一人出现两个当前类型。 */
    Patient selectByIdForUpdate(@Param("id") Long id);
    List<Patient> listByAccountId(@Param("patientAccountId") Long patientAccountId);
    Patient selectByDocument(@Param("documentType") String documentType, @Param("documentNo") String documentNo);
    List<Patient> search(@Param("keyword") String keyword, @Param("documentType") String documentType, @Param("documentNo") String documentNo);
    int insert(Patient patient);
    int update(Patient patient);
}
