package com.neusoft.his.vo;

import java.math.BigDecimal;
import java.util.List;

/** A2药师审方工作台视图；只对PHARMACIST返回，含教学规则提示而非自动处方决策。 */
public record PrescriptionReviewVO(
        Long id, Long prescriptionId, String prescriptionNo, Integer versionNo, String status,
        Long patientId, String patientName, Integer patientAge, String patientGender,
        Long doctorId, String doctorName, BigDecimal totalAmount, String prescriptionStatus,
        String ruleVersion, List<RuleHitVO> ruleHits, List<ItemVO> items,
        String submittedAt, String reviewerName, String reviewedAt, String reviewComment, String doctorResponse
) {
    public record RuleHitVO(String ruleId, String level, String messageZh, String messageEn) {}
    public record ItemVO(Long id, String drugName, String specification, Integer quantity,
                         String usageMethod, String dosage, String frequency, Integer days) {}
}
