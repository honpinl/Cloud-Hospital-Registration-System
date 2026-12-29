package com.neusoft.his.vo;

/** 院区列表/详情基础信息；distanceKm 仅在请求携带经纬度时计算（直线距离，四舍五入两位小数）。 */
public record HospitalVO(Long id, String hospitalCode, String nameZh, String nameEn, String district,
                         String addressZh, String addressEn, String phone,
                         double longitude, double latitude, String introZh, String introEn,
                         int displayOrder, Double distanceKm) {
}
