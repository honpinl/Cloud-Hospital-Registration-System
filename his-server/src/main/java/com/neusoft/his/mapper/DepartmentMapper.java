package com.neusoft.his.mapper;

import com.neusoft.his.domain.Department;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DepartmentMapper {
    List<Department> listAll();
    List<Department> listEnabled();
    /** 可预约的教学模拟科室：启用且已关联启用的真实医院与官方公开科室，可选按真实医院过滤。 */
    List<Department> listEnabledBooking(@Param("realHospitalId") Long realHospitalId);
    Department selectById(@Param("id") Long id);
}
