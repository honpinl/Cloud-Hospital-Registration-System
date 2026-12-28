package com.neusoft.his.controller;

import com.neusoft.his.app.PatientAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.PatientCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.PatientVO;
import org.springframework.web.bind.annotation.*;

/** 窗口建档/查档（FR-02）：仅挂号收费员。 */
@RestController
@RequestMapping("/api/staff/patients")
@RequireRole(RoleCode.REGISTRATION_CASHIER)
public class PatientController {

    private final PatientAppService patientAppService;
    private final MessageService messageService;

    public PatientController(PatientAppService patientAppService, MessageService messageService) {
        this.patientAppService = patientAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<PatientVO> search(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String documentType,
                                      @RequestParam(required = false) String documentNo) {
        return RestBean.ok(patientAppService.searchStaff(keyword, documentType, documentNo),
                messageService.resolve("common.success"));
    }

    @PostMapping
    public RestBean<PatientVO> create(@RequestBody PatientCommand command) {
        return RestBean.ok(patientAppService.createStaff(command), messageService.resolve("common.created"));
    }

    @GetMapping("/{id}")
    public RestBean<PatientVO> get(@PathVariable Long id) {
        return RestBean.ok(patientAppService.getStaff(id), messageService.resolve("common.success"));
    }
}
