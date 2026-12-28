package com.neusoft.his.controller;

import com.neusoft.his.app.RegistrationAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.ArriveRegistrationCommand;
import com.neusoft.his.dto.CancelRegistrationCommand;
import com.neusoft.his.dto.RegisterCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.RegistrationVO;
import org.springframework.web.bind.annotation.*;

/** 窗口挂号、到院确认/现场缴费、退号与挂号单查询（FR-03/07/21；BR-01/02/05/11）。 */
@RestController
@RequestMapping("/api/staff/registrations")
@RequireRole(RoleCode.REGISTRATION_CASHIER)
public class CashierRegistrationController {

    private final RegistrationAppService registrationAppService;
    private final MessageService messageService;

    public CashierRegistrationController(RegistrationAppService registrationAppService, MessageService messageService) {
        this.registrationAppService = registrationAppService;
        this.messageService = messageService;
    }

    @PostMapping
    public RestBean<RegistrationVO> register(@RequestBody RegisterCommand command) {
        RegistrationVO vo = registrationAppService.registerStaff(command);
        String key = "WAIT_PAY".equals(vo.status()) ? "registration.created.waitPay" : "registration.created.waitConsultation";
        return RestBean.ok(vo, messageService.resolve(key));
    }

    @GetMapping
    public RestBean<RegistrationVO> list(@RequestParam(required = false) String status,
                                         @RequestParam(required = false) String channel,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) Long patientId) {
        return RestBean.ok(registrationAppService.listStaff(status, channel, keyword, patientId),
                messageService.resolve("common.success"));
    }

    @GetMapping("/{id}")
    public RestBean<RegistrationVO> get(@PathVariable Long id) {
        return RestBean.ok(registrationAppService.getStaff(id), messageService.resolve("common.success"));
    }

    @PostMapping("/{id}/arrive")
    public RestBean<RegistrationVO> arrive(@PathVariable Long id,
                                           @RequestBody(required = false) ArriveRegistrationCommand command) {
        return RestBean.ok(registrationAppService.arrive(id, command), messageService.resolve("registration.arrived"));
    }

    @PostMapping("/{id}/cancel")
    public RestBean<RegistrationVO> cancel(@PathVariable Long id,
                                           @RequestBody(required = false) CancelRegistrationCommand command) {
        return RestBean.ok(registrationAppService.cancelStaff(id, command), messageService.resolve("registration.cancelled"));
    }
}
