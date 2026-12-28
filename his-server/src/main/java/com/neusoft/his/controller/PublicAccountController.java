package com.neusoft.his.controller;

import com.neusoft.his.app.PatientAccountAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.dto.ChangePasswordCommand;
import com.neusoft.his.dto.UpdatePreferenceCommand;
import com.neusoft.his.dto.UpdateProfileCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.PreferenceVO;
import com.neusoft.his.vo.PublicAccountVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/me")
@RequirePublic
public class PublicAccountController {

    private final PatientAccountAppService patientAccountAppService;
    private final MessageService messageService;

    public PublicAccountController(PatientAccountAppService patientAccountAppService, MessageService messageService) {
        this.patientAccountAppService = patientAccountAppService;
        this.messageService = messageService;
    }

    @GetMapping("/profile")
    public RestBean<PublicAccountVO> profile() {
        return RestBean.ok(patientAccountAppService.getProfile(), messageService.resolve("common.success"));
    }

    @PutMapping("/profile")
    public RestBean<PublicAccountVO> updateProfile(@RequestBody UpdateProfileCommand command) {
        return RestBean.ok(patientAccountAppService.updateProfile(command), messageService.resolve("common.success"));
    }

    @PutMapping("/password")
    public RestBean<Object> changePassword(@RequestBody ChangePasswordCommand command) {
        patientAccountAppService.changePassword(command);
        return RestBean.ok((Object) null, messageService.resolve("common.success"));
    }

    @GetMapping("/preferences")
    public RestBean<PreferenceVO> getPreference() {
        return RestBean.ok(patientAccountAppService.getPreference(), messageService.resolve("common.success"));
    }

    @PutMapping("/preferences")
    public RestBean<PreferenceVO> updatePreference(@RequestBody UpdatePreferenceCommand command) {
        return RestBean.ok(patientAccountAppService.updatePreference(command), messageService.resolve("common.success"));
    }
}
