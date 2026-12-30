package com.neusoft.his.vo;

import java.math.BigDecimal;

/**
 * 挂号记录关联的真实医院公开科室位置（用于“我的挂号”直接查看已预约科室的具体位置）。
 * 医院名称/地址/电话、科室位置、来源与采集日期均来自医院官网公开信息；published=false 表示官网未公开固定位置。
 * 医生、排班与号源仍为教学模拟数据，不代表医院真实出诊。
 */
public record RegistrationLocationVO(Long hospitalId, String hospitalNameZh, String hospitalNameEn,
                                     String hospitalAddressZh, String hospitalAddressEn, String hospitalPhone,
                                     BigDecimal longitude, BigDecimal latitude,
                                     Long realDepartmentId, String departmentNameZh, String departmentNameEn,
                                     boolean published,
                                     String buildingZh, String buildingEn, String floorZh, String floorEn,
                                     String areaZh, String areaEn,
                                     String noteZh, String noteEn, String sourceUrl, String verifiedAt) {
}
