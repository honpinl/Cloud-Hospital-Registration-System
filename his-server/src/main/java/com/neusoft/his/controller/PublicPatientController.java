package com.neusoft.his.controller;

import com.neusoft.his.app.PatientAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.dto.PatientCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.PatientVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/me/patients")
@RequirePublic
public class PublicPatientController {

    private final PatientAppService patientAppService;
    private final MessageService messageService;

    public PublicPatientController(PatientAppService patientAppService, MessageService messageService) {
        this.patientAppService = patientAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<PatientVO> list() {
        return RestBean.ok(patientAppService.listMine(), messageService.resolve("common.success"));
    }

    @PostMapping
    public RestBean<PatientVO> create(@RequestBody PatientCommand command) {
        return RestBean.ok(patientAppService.createPublic(command), messageService.resolve("common.created"));
    }

    @PutMapping("/{id}")
    public RestBean<PatientVO> update(@PathVariable Long id, @RequestBody PatientCommand command) {
        return RestBean.ok(patientAppService.updateMine(id, command), messageService.resolve("common.success"));
    }
}
