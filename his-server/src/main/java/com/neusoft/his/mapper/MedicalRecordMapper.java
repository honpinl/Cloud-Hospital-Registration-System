package com.neusoft.his.mapper;

import com.neusoft.his.domain.MedicalRecord;
import org.apache.ibatis.annotations.Param;

public interface MedicalRecordMapper {
    MedicalRecord selectByRegistrationId(@Param("registrationId") Long registrationId);
    int insert(MedicalRecord record);
    int updateContent(MedicalRecord record);
}
