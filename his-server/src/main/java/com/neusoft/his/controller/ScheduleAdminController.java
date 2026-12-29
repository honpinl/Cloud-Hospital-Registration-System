package com.neusoft.his.controller;

import com.neusoft.his.app.ScheduleAdminAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.ScheduleVO;
import org.springframework.web.bind.annotation.*;

/** P1-C 排班运营教学候选，接口全部仅 ROOT；不代表 AP-02 已获正式业务确认。 */
@RestController
@RequestMapping("/api/staff/admin/schedules")
@RequireRole(RoleCode.ROOT)
public class ScheduleAdminController {
    private final ScheduleAdminAppService service;
    private final MessageService messages;

    public ScheduleAdminController(ScheduleAdminAppService service, MessageService messages) {
        this.service = service;
        this.messages = messages;
    }

    @GetMapping
    public RestBean<ScheduleVO> list(@RequestParam(required = false) String from,
                                     @RequestParam(required = false) String to,
                                     @RequestParam(required = false) Long departmentId,
                                     @RequestParam(required = false) Long doctorId,
                                     @RequestParam(required = false) String status) {
        return RestBean.ok(service.listForAdmin(from, to, departmentId, doctorId, status), messages.resolve("common.success"));
    }

    @PostMapping
    public RestBean<ScheduleVO> create(@RequestBody(required = false) ScheduleAdminAppService.ScheduleAdminCommand command) {
        return RestBean.ok(service.create(command, null), messages.resolve("schedule.admin.created"));
    }

    @PutMapping("/{id}/slots")
    public RestBean<ScheduleVO> adjustSlots(@PathVariable Long id, @RequestBody(required = false) ScheduleAdminAppService.SlotsCommand command) {
        return RestBean.ok(service.adjustSlots(id, command), messages.resolve("schedule.admin.slotsUpdated"));
    }

    @PutMapping("/{id}/status")
    public RestBean<ScheduleVO> changeStatus(@PathVariable Long id, @RequestBody(required = false) ScheduleAdminAppService.StatusCommand command) {
        return RestBean.ok(service.changeStatus(id, command), messages.resolve("schedule.admin.statusUpdated"));
    }
}
