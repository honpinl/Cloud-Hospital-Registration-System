package com.neusoft.his.vo;

/** 科室主数据；realHospitalId/realDepartmentId 表示该教学模拟挂号科室所基于的真实医院公开科室。 */
public record DepartmentVO(Long id, String deptCode, String deptType, String nameZh, String nameEn, Long specialtyId,
                           Long realHospitalId, Long realDepartmentId, String categoryZh, String categoryEn) {
}
