package com.neusoft.his.controller;

import com.neusoft.his.app.DashboardAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.support.MessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ROOT 运营数据看板：聚合只读接口，仅系统管理员可用。 */
@RestController
@RequestMapping("/api/staff/admin/dashboard")
@RequireRole(RoleCode.ROOT)
public class DashboardController {

    private final DashboardAppService dashboardAppService;
    private final MessageService messageService;

    public DashboardController(DashboardAppService dashboardAppService, MessageService messageService) {
        this.dashboardAppService = dashboardAppService;
        this.messageService = messageService;
    }

    @GetMapping("/overview")
    public RestBean<DashboardAppService.OverviewVO> overview() {
        return RestBean.ok(dashboardAppService.overview(), messageService.resolve("common.success"));
    }
}
