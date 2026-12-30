package com.neusoft.his.controller;

import com.neusoft.his.app.StaffAuthAppService;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.dto.ForgotPasswordCommand;
import com.neusoft.his.dto.StaffLoginCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.StaffLoginVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff/auth")
public class StaffAuthController {

    private final StaffAuthAppService staffAuthAppService;
    private final MessageService messageService;

    public StaffAuthController(StaffAuthAppService staffAuthAppService, MessageService messageService) {
        this.staffAuthAppService = staffAuthAppService;
        this.messageService = messageService;
    }

    @PostMapping("/login")
    public RestBean<StaffLoginVO> login(@RequestBody StaffLoginCommand command) {
        return RestBean.ok(staffAuthAppService.login(command), messageService.resolve("common.success"));
    }

    /** 忘记密码（教学演示）：无需短信/邮箱验证，凭员工账号登录名直接设置新密码。 */
    @PostMapping("/forgot-password")
    public RestBean<Object> forgotPassword(@RequestBody ForgotPasswordCommand command) {
        staffAuthAppService.resetPassword(command);
        return RestBean.ok((Object) null, messageService.resolve("account.password.reset"));
    }

    @GetMapping("/me")
    public RestBean<StaffLoginVO> me() {
        return RestBean.ok(staffAuthAppService.me(), messageService.resolve("common.success"));
    }

    @PostMapping("/logout")
    public RestBean<Object> logout(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            staffAuthAppService.logout(header.substring(7).trim());
        }
        return RestBean.ok((Object) null, messageService.resolve("common.success"));
    }
}
