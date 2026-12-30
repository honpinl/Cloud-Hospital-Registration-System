package com.neusoft.his.controller;

import com.neusoft.his.app.PatientAccountAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.dto.ForgotPasswordCommand;
import com.neusoft.his.dto.PublicLoginCommand;
import com.neusoft.his.dto.PublicRegisterCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.PublicLoginVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/auth")
public class PublicAuthController {

    private final PatientAccountAppService patientAccountAppService;
    private final MessageService messageService;

    public PublicAuthController(PatientAccountAppService patientAccountAppService, MessageService messageService) {
        this.patientAccountAppService = patientAccountAppService;
        this.messageService = messageService;
    }

    @PostMapping("/register")
    public RestBean<PublicLoginVO> register(@RequestBody PublicRegisterCommand command) {
        return RestBean.ok(patientAccountAppService.register(command), messageService.resolve("common.created"));
    }

    @PostMapping("/login")
    public RestBean<PublicLoginVO> login(@RequestBody PublicLoginCommand command) {
        return RestBean.ok(patientAccountAppService.login(command), messageService.resolve("common.success"));
    }

    /** 忘记密码（教学演示）：无需短信/邮箱验证，凭公众账号登录名直接设置新密码。 */
    @PostMapping("/forgot-password")
    public RestBean<Object> forgotPassword(@RequestBody ForgotPasswordCommand command) {
        patientAccountAppService.resetPassword(command);
        return RestBean.ok((Object) null, messageService.resolve("account.password.reset"));
    }

    @PostMapping("/logout")
    @RequirePublic
    public RestBean<Object> logout(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            patientAccountAppService.logout(header.substring(7).trim());
        }
        return RestBean.ok((Object) null, messageService.resolve("common.success"));
    }
}
