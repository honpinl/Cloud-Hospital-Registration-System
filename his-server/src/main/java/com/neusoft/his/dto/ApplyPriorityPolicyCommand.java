package com.neusoft.his.dto;

/** 填写对应类型的模拟申请；confirmed必须为true才可提交。 */
public record ApplyPriorityPolicyCommand(Long patientId, String policyCode, String statement, Boolean confirmed) {
}
