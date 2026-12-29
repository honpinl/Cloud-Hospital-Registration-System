package com.neusoft.his.vo;

import java.util.List;

/** 模拟就医位置指引：业务节点来自本人真实挂号记录，位置文案/路线均为教学模拟。 */
public record VisitGuideVO(boolean demo, boolean locationAvailable, Long registrationId, String registrationNo,
                           String departmentNameZh, String departmentNameEn, String doctorNameZh,
                           String doctorNameEn, String workDate, String period, String campusZh, String campusEn,
                           String buildingZh, String buildingEn, String floorZh, String floorEn, String areaZh,
                           String areaEn, String roomZh, String roomEn, String windowZh, String windowEn,
                           String fallbackMessageKey, List<VisitGuideStepVO> steps) {
}
