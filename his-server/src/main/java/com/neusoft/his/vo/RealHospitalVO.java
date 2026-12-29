package com.neusoft.his.vo;

/** 真实医院参考（成都二甲及以上试点）。仅作就医指引参考，不代表医院官方挂号。 */
public record RealHospitalVO(Long id, String hospitalCode, String nameZh, String nameEn,
                             String gradeCode, String gradeLabelZh, String gradeLabelEn,
                             String district, String addressZh, String addressEn, String phone,
                             double longitude, double latitude, String introZh, String introEn,
                             String officialWebsite, String sourceUrl, String sourceName,
                             String verifiedAt, int displayOrder, int departmentCount, Double distanceKm) {
}
