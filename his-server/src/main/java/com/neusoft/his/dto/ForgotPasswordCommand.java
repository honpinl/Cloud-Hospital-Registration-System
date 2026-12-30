package com.neusoft.his.dto;

/**
 * 忘记密码（教学演示）：无需短信/邮箱验证码，凭登录名直接设置新密码。
 * loginName 为公众账号或员工账号的登录名；newPassword 长度 6～64。
 */
public record ForgotPasswordCommand(String loginName, String newPassword) {
}
