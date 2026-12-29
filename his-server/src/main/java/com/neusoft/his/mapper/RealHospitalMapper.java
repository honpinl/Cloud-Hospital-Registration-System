package com.neusoft.his.mapper;

import com.neusoft.his.domain.RealHospital;
import com.neusoft.his.domain.RealHospitalDepartment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface RealHospitalMapper {
    List<RealHospital> listEnabled();
    RealHospital selectById(@Param("id") Long id);
    List<RealHospitalDepartment> listDepartmentsByHospitalId(@Param("hospitalId") Long hospitalId);
    RealHospitalDepartment selectDepartmentById(@Param("id") Long id);
}
