package com.neusoft.his.controller;

import com.neusoft.his.app.StaffAccountAdminAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.UpdateRoleMenusCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.DepartmentVO;
import com.neusoft.his.vo.RoleVO;
import org.springframework.web.bind.annotation.*;

/** ROOT 角色菜单与科室只读查询（FR-27；基础数据写入范围按 AP-02 待确认，不默认授权）。 */
@RestController
@RequestMapping("/api/staff/admin")
@RequireRole(RoleCode.ROOT)
public class AdminRoleController {

    private final StaffAccountAdminAppService adminAppService;
    private final MessageService messageService;

    public AdminRoleController(StaffAccountAdminAppService adminAppService, MessageService messageService) {
        this.adminAppService = adminAppService;
        this.messageService = messageService;
    }

    @GetMapping("/roles")
    public RestBean<RoleVO> roles() {
        return RestBean.ok(adminAppService.listRoles(), messageService.resolve("common.success"));
    }

    @PutMapping("/roles/{id}/menus")
    public RestBean<RoleVO> updateMenus(@PathVariable Long id, @RequestBody UpdateRoleMenusCommand command) {
        return RestBean.ok(adminAppService.updateRoleMenus(id, command), messageService.resolve("common.success"));
    }

    @GetMapping("/departments")
    public RestBean<DepartmentVO> departments() {
        return RestBean.ok(adminAppService.listDepartments(), messageService.resolve("common.success"));
    }
}
