package com.neusoft.his.vo;

import java.util.List;

/** 真实医院参考详情：医院信息 + 官方公开科室与院内位置。 */
public record RealHospitalDetailVO(RealHospitalVO hospital, List<RealHospitalDepartmentVO> departments) {
}
