package com.neusoft.his.mapper;

import com.neusoft.his.domain.Department;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DepartmentMapper {
    List<Department> listAll();
    List<Department> listEnabled();
    Department selectById(@Param("id") Long id);
}
