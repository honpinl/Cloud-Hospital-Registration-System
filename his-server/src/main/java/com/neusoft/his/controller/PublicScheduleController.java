package com.neusoft.his.controller;

import com.neusoft.his.app.ScheduleAppService;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.DepartmentVO;
import com.neusoft.his.vo.ScheduleVO;
import com.neusoft.his.vo.SpecialtyCategoryVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 公开号源查询（游客可访问；FR-01）。 */
@RestController
@RequestMapping("/api/public")
public class PublicScheduleController {

    private final ScheduleAppService scheduleAppService;
    private final MessageService messageService;

    public PublicScheduleController(ScheduleAppService scheduleAppService, MessageService messageService) {
        this.scheduleAppService = scheduleAppService;
        this.messageService = messageService;
    }

    @GetMapping("/schedules")
    public RestBean<ScheduleVO> schedules(@RequestParam(required = false) Long departmentId,
                                          @RequestParam(required = false) Long doctorId,
                                          @RequestParam(required = false) String workDate,
                                          @RequestParam(required = false) String period,
                                          @RequestParam(required = false) Long realHospitalId) {
        return RestBean.ok(scheduleAppService.listAvailable(departmentId, doctorId, workDate, period, realHospitalId),
                messageService.resolve("common.success"));
    }

    @GetMapping("/departments")
    public RestBean<DepartmentVO> departments(@RequestParam(required = false) Long realHospitalId) {
        return RestBean.ok(scheduleAppService.listDepartments(realHospitalId), messageService.resolve("common.success"));
    }

    @GetMapping("/specialty-categories")
    public RestBean<SpecialtyCategoryVO> specialtyCategories() {
        return RestBean.ok(scheduleAppService.listSpecialtyCategories(), messageService.resolve("common.success"));
    }
}
