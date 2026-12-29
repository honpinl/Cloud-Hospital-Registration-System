package com.neusoft.his.vo;

import java.util.List;

/** 报告中心的一张已完成医技单及全部历史报告版本。 */
public record ReportOrderVO(
        Long techOrderId, String orderNo, Long registrationId, String patientName,
        String techType, String departmentNameZh, String departmentNameEn, String completedAt,
        String legacyResult,
        List<TechReportVO> reports
) {
}
