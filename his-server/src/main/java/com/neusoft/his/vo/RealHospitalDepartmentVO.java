package com.neusoft.his.vo;

/**
 * 真实医院官方公开科室；locationPublished=false 表示官网未公开固定楼层/诊室。
 * bookingDepartmentId 非空表示该科室已关联教学模拟预约挂号科室（医生/排班/号源为教学模拟）。
 */
public record RealHospitalDepartmentVO(Long id, Long hospitalId, String nameZh, String nameEn,
                                       String categoryZh, String categoryEn,
                                       String buildingZh, String buildingEn,
                                       String floorZh, String floorEn,
                                       String areaZh, String areaEn,
                                       String locationNoteZh, String locationNoteEn,
                                       boolean locationPublished, String sourceUrl, String verifiedAt,
                                       Long bookingDepartmentId) {
}
