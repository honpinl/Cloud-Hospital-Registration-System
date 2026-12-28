package com.neusoft.his.vo;

import java.util.List;

public record StaffLoginVO(String token, Long staffId, String staffNo, String loginName, String nameZh, String nameEn, String roleCode, String roleNameZh, String roleNameEn, Long departmentId, String departmentNameZh, String departmentNameEn, List<String> menus) {
}
