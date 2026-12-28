package com.neusoft.his.mapper;

import com.neusoft.his.domain.Role;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface RoleMapper {
    List<Role> listAll();
    Role selectById(@Param("id") Long id);
    Role selectByCode(@Param("roleCode") String roleCode);
    int updateMenuCodes(@Param("id") Long id, @Param("menuCodes") String menuCodes);
}
