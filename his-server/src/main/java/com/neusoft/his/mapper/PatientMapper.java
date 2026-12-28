package com.neusoft.his.mapper;

import com.neusoft.his.domain.Patient;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface PatientMapper {
    Patient selectById(@Param("id") Long id);
    List<Patient> listByAccountId(@Param("patientAccountId") Long patientAccountId);
    Patient selectByDocument(@Param("documentType") String documentType, @Param("documentNo") String documentNo);
    List<Patient> search(@Param("keyword") String keyword, @Param("documentType") String documentType, @Param("documentNo") String documentNo);
    int insert(Patient patient);
    int update(Patient patient);
}
