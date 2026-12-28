package com.neusoft.his.controller;

import com.neusoft.his.app.RegistrationAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.dto.CancelRegistrationCommand;
import com.neusoft.his.dto.RegisterCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.RegistrationVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/registrations")
@RequirePublic
public class PublicRegistrationController {

    private final RegistrationAppService registrationAppService;
    private final MessageService messageService;

    public PublicRegistrationController(RegistrationAppService registrationAppService, MessageService messageService) {
        this.registrationAppService = registrationAppService;
        this.messageService = messageService;
    }

    @PostMapping
    public RestBean<RegistrationVO> register(@RequestBody RegisterCommand command) {
        RegistrationVO vo = registrationAppService.registerPublic(command);
        return RestBean.ok(vo, messageService.resolve("registration.created.reserved"));
    }

    @GetMapping
    public RestBean<RegistrationVO> list(@RequestParam(required = false) String status) {
        return RestBean.ok(registrationAppService.listPublic(status), messageService.resolve("common.success"));
    }

    @GetMapping("/{id}")
    public RestBean<RegistrationVO> get(@PathVariable Long id) {
        return RestBean.ok(registrationAppService.getPublic(id), messageService.resolve("common.success"));
    }

    @PostMapping("/{id}/cancel")
    public RestBean<RegistrationVO> cancel(@PathVariable Long id,
                                           @RequestBody(required = false) CancelRegistrationCommand command) {
        return RestBean.ok(registrationAppService.cancelPublic(id, command), messageService.resolve("registration.cancelled"));
    }
}
