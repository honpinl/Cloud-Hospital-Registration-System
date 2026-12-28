package com.neusoft.his.dto;

public record StaffAccountCommand(String loginName, String staffNo, String nameZh, String nameEn, Long roleId, Long departmentId, String password, Boolean enabled) {
}
