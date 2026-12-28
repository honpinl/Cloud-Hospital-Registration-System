package com.neusoft.his.vo;

public record StaffAccountVO(Long id, String staffNo, String loginName, String nameZh, String nameEn, Long roleId, String roleCode, String roleNameZh, String roleNameEn, Long departmentId, String departmentNameZh, String departmentNameEn, boolean enabled, String createdAt) {
}
