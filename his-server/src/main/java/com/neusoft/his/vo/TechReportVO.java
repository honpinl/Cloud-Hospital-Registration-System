package com.neusoft.his.vo;

import java.util.List;

/** A1报告版本VO；结构化行由服务端校验后持久化、此处返回白名单纯值。 */
public record TechReportVO(
        Long id, Long techOrderId, Integer versionNo, String status,
        String reportTitle, String findings, String conclusion, List<ReportRowVO> rows,
        boolean critical, Long createdBy, String createdAt, String updatedAt,
        Long submittedBy, String submittedAt, Long reviewedBy, String reviewedAt,
        String reviewComment, Long publishedBy, String publishedAt
) {
}
