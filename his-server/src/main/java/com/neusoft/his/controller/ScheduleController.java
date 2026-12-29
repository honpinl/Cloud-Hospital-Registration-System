package com.neusoft.his.controller;

import com.neusoft.his.app.ScheduleAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.ScheduleVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 窗口端号源查询：与公众端共享同一号源池（FR-01）。 */
@RestController
@RequestMapping("/api/staff/schedules")
@RequireRole(RoleCode.REGISTRATION_CASHIER)
public class ScheduleController {

    private final ScheduleAppService scheduleAppService;
    private final MessageService messageService;

    public ScheduleController(ScheduleAppService scheduleAppService, MessageService messageService) {
        this.scheduleAppService = scheduleAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<ScheduleVO> list(@RequestParam(required = false) Long departmentId,
                                     @RequestParam(required = false) Long doctorId,
                                     @RequestParam(required = false) String workDate,
                                     @RequestParam(required = false) String period,
                                     @RequestParam(required = false) Long realHospitalId) {
        return RestBean.ok(scheduleAppService.listAvailable(departmentId, doctorId, workDate, period, realHospitalId),
                messageService.resolve("common.success"));
    }
}
