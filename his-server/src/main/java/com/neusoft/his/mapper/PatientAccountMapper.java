package com.neusoft.his.mapper;

import com.neusoft.his.domain.PatientAccount;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PatientAccountMapper {
    PatientAccount selectByLoginName(@Param("loginName") String loginName);
    List<PatientAccount> selectByName(@Param("name") String name);
    PatientAccount selectById(@Param("id") Long id);
    int insert(PatientAccount account);
    int updateProfile(PatientAccount account);
    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);
    int updateLastLogin(@Param("id") Long id, @Param("lastLoginAt") LocalDateTime lastLoginAt);
}
