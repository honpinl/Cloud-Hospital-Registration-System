package com.neusoft.his.controller;

import com.neusoft.his.app.P1bAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import org.springframework.web.bind.annotation.*;

/** P1-B公众端：信誉摘要、同日提示、取号/签到、替诊告知响应。全部以实际就诊人归属校验。 */
@RestController
@RequestMapping("/api/public/p1b")
@RequirePublic
public class P1bPublicController {
    private final P1bAppService service;
    private final MessageService messages;
    public P1bPublicController(P1bAppService service, MessageService messages) { this.service = service; this.messages = messages; }

    @GetMapping("/credit")
    public RestBean<P1bAppService.CreditVO> credit() { return RestBean.ok(service.myCredits(), messages.resolve("common.success")); }

    @GetMapping("/duplicate-check")
    public RestBean<P1bAppService.DuplicateCheckVO> duplicate(@RequestParam Long patientId, @RequestParam Long scheduleId) {
        return RestBean.ok(service.publicDuplicate(patientId, scheduleId), messages.resolve("common.success"));
    }

    @PostMapping("/registrations/{id}/attendance")
    public RestBean<P1bAppService.AttendanceVO> attendance(@PathVariable Long id, @RequestBody P1bAppService.AttendanceCommand command) {
        return RestBean.ok(service.recordPublicAttendance(id, command == null ? null : command.actionType()), messages.resolve("common.success"));
    }

    @GetMapping("/replacement-offers")
    public RestBean<P1bAppService.ReplacementVO> replacements() { return RestBean.ok(service.listReplacements(true), messages.resolve("common.success")); }

    @PostMapping("/replacement-offers/{id}/respond")
    public RestBean<P1bAppService.ReplacementVO> respond(@PathVariable Long id, @RequestBody P1bAppService.ReplacementRespondCommand command) {
        return RestBean.ok(service.respondReplacement(id, command == null ? null : command.accept()), messages.resolve("common.success"));
    }
}
