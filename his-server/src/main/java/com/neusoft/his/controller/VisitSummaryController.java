package com.neusoft.his.controller;

import com.neusoft.his.app.VisitSummaryAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.SaveVisitSummaryCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.VisitSummaryVO;
import org.springframework.web.bind.annotation.*;

/** B1医生发布患者版小结：仅门诊医生，只可写本人接诊的已完成诊次；患者读取走公众D0详情。 */
@RestController
@RequestMapping("/api/staff/visit-summaries")
@RequireRole(RoleCode.OUTPATIENT_DOCTOR)
public class VisitSummaryController {
    private final VisitSummaryAppService service;
    private final MessageService messages;
    public VisitSummaryController(VisitSummaryAppService service, MessageService messages) { this.service = service; this.messages = messages; }
    @GetMapping
    public RestBean<VisitSummaryVO> list() { return RestBean.ok(service.listMine(), messages.resolve("common.success")); }
    @PostMapping("/registrations/{registrationId}")
    public RestBean<VisitSummaryVO> create(@PathVariable Long registrationId, @RequestBody(required = false) SaveVisitSummaryCommand command) {
        return RestBean.ok(service.createDraft(registrationId, command), messages.resolve("summary.draft.saved"));
    }
    @PutMapping("/{id}")
    public RestBean<VisitSummaryVO> update(@PathVariable Long id, @RequestBody(required = false) SaveVisitSummaryCommand command) {
        return RestBean.ok(service.updateDraft(id, command), messages.resolve("summary.draft.saved"));
    }
    @PostMapping("/{id}/publish")
    public RestBean<VisitSummaryVO> publish(@PathVariable Long id) {
        return RestBean.ok(service.publish(id), messages.resolve("summary.published"));
    }
    @PostMapping("/registrations/{registrationId}/revision")
    public RestBean<VisitSummaryVO> revise(@PathVariable Long registrationId) {
        return RestBean.ok(service.revise(registrationId), messages.resolve("summary.revision.created"));
    }
}
