package com.neusoft.his.mapper;

import com.neusoft.his.domain.StaffAccount;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface StaffAccountMapper {
    StaffAccount selectByLoginName(@Param("loginName") String loginName);
    StaffAccount selectById(@Param("id") Long id);
    List<StaffAccount> list(@Param("keyword") String keyword, @Param("roleCode") String roleCode);
    int countByLoginNameOrStaffNo(@Param("loginName") String loginName, @Param("staffNo") String staffNo);
    int insert(StaffAccount account);
    int update(StaffAccount account);
    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);
    int updateEnabled(@Param("id") Long id, @Param("enabled") Boolean enabled);
}
