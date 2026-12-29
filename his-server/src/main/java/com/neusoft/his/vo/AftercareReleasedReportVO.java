package com.neusoft.his.vo;

import java.util.List;

/** 患者端只返回已发布版本，不含草稿、待审、退回、被替代版本或内部审核意见。 */
public record AftercareReleasedReportVO(
        Long reportId, String orderNo, String techType, String reportTitle, Integer versionNo,
        String findings, String conclusion, List<ReportRowVO> rows, boolean critical, String publishedAt
) {
}
