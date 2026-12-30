package com.neusoft.his.vo;

/** 龙泉驿区真实医院参考（二乙及以上）。医院信息为官网公开资料；预约入口仅提供教学模拟号源，不代表医院官方挂号。 */
public record RealHospitalVO(Long id, String hospitalCode, String nameZh, String nameEn,
                             String gradeCode, String gradeLabelZh, String gradeLabelEn,
                             String district, String addressZh, String addressEn, String phone,
                             double longitude, double latitude, String introZh, String introEn,
                             String officialWebsite, String sourceUrl, String sourceName,
                             String verifiedAt, int displayOrder, int departmentCount, Double distanceKm) {
}
