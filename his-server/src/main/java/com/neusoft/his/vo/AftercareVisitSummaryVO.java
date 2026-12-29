package com.neusoft.his.vo;

/** 公众端“我的就诊记录”列表：仅已完成诊次的显示白名单，不含证件号/电话/费用或内部审核字段。 */
public record AftercareVisitSummaryVO(
        Long registrationId,
        String registrationNo,
        String visitDate,
        String period,
        String departmentNameZh,
        String departmentNameEn,
        String doctorNameZh,
        String doctorNameEn
) {
}
