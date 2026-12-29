package com.neusoft.his.controller;

import com.neusoft.his.app.P1bAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.support.MessageService;
import org.springframework.web.bind.annotation.*;

/** P1-B收费窗口教学候选：到院取号/签到、冲突提示、信用查询/结算、非患者原因替诊告知与人工跟进。 */
@RestController
@RequestMapping("/api/staff/p1b")
@RequireRole(RoleCode.REGISTRATION_CASHIER)
public class P1bStaffController {
    private final P1bAppService service;
    private final MessageService messages;
    public P1bStaffController(P1bAppService service, MessageService messages) { this.service = service; this.messages = messages; }

    @GetMapping("/policy")
    public RestBean<P1bAppService.PolicyVO> policy() { return RestBean.ok(service.policy(), messages.resolve("common.success")); }

    @GetMapping("/credit/{patientId}")
    public RestBean<P1bAppService.CreditVO> credit(@PathVariable Long patientId) { return RestBean.ok(service.staffCredit(patientId), messages.resolve("common.success")); }

    @PostMapping("/settle-no-shows")
    public RestBean<Integer> settle() { return RestBean.ok(service.settleDueNoShows(), messages.resolve("common.success")); }

    @GetMapping("/duplicate-check")
    public RestBean<P1bAppService.DuplicateCheckVO> duplicate(@RequestParam Long patientId, @RequestParam Long scheduleId) {
        return RestBean.ok(service.checkDuplicate(patientId, scheduleId), messages.resolve("common.success"));
    }

    @PostMapping("/registrations/{id}/attendance")
    public RestBean<P1bAppService.AttendanceVO> attendance(@PathVariable Long id, @RequestBody P1bAppService.AttendanceCommand command) {
        return RestBean.ok(service.recordStaffAttendance(id, command == null ? null : command.actionType()), messages.resolve("common.success"));
    }

    @GetMapping("/replacements")
    public RestBean<P1bAppService.ReplacementVO> replacements() { return RestBean.ok(service.listReplacements(false), messages.resolve("common.success")); }

    @GetMapping("/replacements/eligible")
    public RestBean<P1bAppService.EligibleReplacementVO> eligible(@RequestParam Long registrationId) {
        return RestBean.ok(service.eligibleSchedules(registrationId), messages.resolve("common.success"));
    }

    @PostMapping("/replacements")
    public RestBean<P1bAppService.ReplacementVO> create(@RequestBody P1bAppService.ReplacementCreateCommand command) {
        return RestBean.ok(service.createReplacement(command), messages.resolve("common.success"));
    }

    @PostMapping("/replacements/{id}/follow-up")
    public RestBean<P1bAppService.ReplacementVO> followUp(@PathVariable Long id, @RequestBody P1bAppService.FollowUpCommand command) {
        return RestBean.ok(service.followUpReplacement(id, command), messages.resolve("common.success"));
    }
}
