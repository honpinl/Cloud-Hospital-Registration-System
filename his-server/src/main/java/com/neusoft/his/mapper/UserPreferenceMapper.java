package com.neusoft.his.mapper;

import com.neusoft.his.domain.UserPreference;
import org.apache.ibatis.annotations.Param;

public interface UserPreferenceMapper {
    UserPreference selectByAccountId(@Param("patientAccountId") Long patientAccountId);
    int insert(UserPreference preference);
    int update(UserPreference preference);
}
