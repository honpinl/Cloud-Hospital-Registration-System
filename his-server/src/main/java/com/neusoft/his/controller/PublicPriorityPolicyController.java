package com.neusoft.his.controller;

import com.neusoft.his.app.PatientPriorityPolicyAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.dto.ApplyPriorityPolicyCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.PatientPriorityStatusVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** P2 FR-23 教学模拟优待政策：仅公众账号本人读取/申请/撤回，无员工审核入口。 */
@RestController
@RequestMapping("/api/public/me/priority-policies")
@RequirePublic
public class PublicPriorityPolicyController {
    private final PatientPriorityPolicyAppService service;
    private final MessageService messageService;

    public PublicPriorityPolicyController(PatientPriorityPolicyAppService service, MessageService messageService) {
        this.service = service;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<PatientPriorityStatusVO> list() {
        return RestBean.ok(service.myPriorityPolicies(), messageService.resolve("common.success"));
    }

    @PostMapping("/applications")
    public RestBean<PatientPriorityStatusVO> apply(@RequestBody(required = false) ApplyPriorityPolicyCommand command) {
        return RestBean.ok(service.apply(command), messageService.resolve("priority.autoApproved"));
    }

    @DeleteMapping("/applications/{id}")
    public RestBean<PatientPriorityStatusVO> withdraw(@PathVariable Long id) {
        return RestBean.ok(service.withdraw(id), messageService.resolve("priority.withdrawn"));
    }
}
