package com.neusoft.his.vo;

import java.util.List;

/**
 * P1-D0 诊后派生只读记录。只展示已完成就诊的最终诊断/医生建议、已发药处方用法和已完成项目名称。
 * 这不是正式“患者版就诊小结”：不含草稿、内部病史、检查结果原文，未引入发布审批状态。
 */
public record AftercareVisitDetailVO(
        Long registrationId,
        String registrationNo,
        String visitDate,
        String period,
        String departmentNameZh,
        String departmentNameEn,
        String doctorNameZh,
        String doctorNameEn,
        String finalDiagnosis,
        String doctorAdvice,
        List<AftercareMedicationVO> medications,
        List<AftercareExaminationVO> examinations,
        List<AftercareReleasedReportVO> releasedReports,
        List<AftercareMedicationGuidanceVO> medicationGuidances,
        AftercarePublishedSummaryVO publishedSummary
) {
}
