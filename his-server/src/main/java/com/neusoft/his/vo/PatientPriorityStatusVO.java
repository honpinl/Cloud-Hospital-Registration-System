package com.neusoft.his.vo;

import java.util.List;

/** 登录账号名下实际就诊人的优待政策信息；仅公众本人可读。 */
public record PatientPriorityStatusVO(
        Long patientId, String patientName, ActivePolicyVO current,
        List<PolicyOptionVO> policies, List<ApplicationVO> history
) {
    public record ActivePolicyVO(Long id, String applicationNo, String policyCode, String policyNameZh, String policyNameEn,
                                 String declaredStatement, String status, String approvalMode, String submittedAt) {}

    public record PolicyOptionVO(String code, String nameZh, String nameEn, String conditionZh, String conditionEn,
                                 boolean selected) {}

    public record ApplicationVO(Long id, String applicationNo, String policyCode, String policyNameZh, String policyNameEn,
                                String declaredStatement, String status, String approvalMode,
                                String submittedAt, String endedAt) {}
}
