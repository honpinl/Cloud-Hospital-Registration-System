package com.neusoft.his.controller;

import com.neusoft.his.app.StaffAccountAdminAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.ResetPasswordCommand;
import com.neusoft.his.dto.StaffAccountCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.StaffAccountVO;
import org.springframework.web.bind.annotation.*;

/** ROOT 员工账号管理（FR-27）。 */
@RestController
@RequestMapping("/api/staff/admin/staff-accounts")
@RequireRole(RoleCode.ROOT)
public class AdminStaffAccountController {

    private final StaffAccountAdminAppService adminAppService;
    private final MessageService messageService;

    public AdminStaffAccountController(StaffAccountAdminAppService adminAppService, MessageService messageService) {
        this.adminAppService = adminAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<StaffAccountVO> list(@RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String roleCode) {
        return RestBean.ok(adminAppService.listStaff(keyword, roleCode), messageService.resolve("common.success"));
    }

    @PostMapping
    public RestBean<StaffAccountVO> create(@RequestBody StaffAccountCommand command) {
        return RestBean.ok(adminAppService.createStaff(command), messageService.resolve("common.created"));
    }

    @PutMapping("/{id}")
    public RestBean<StaffAccountVO> update(@PathVariable Long id, @RequestBody StaffAccountCommand command) {
        return RestBean.ok(adminAppService.updateStaff(id, command), messageService.resolve("common.success"));
    }

    @PostMapping("/{id}/reset-password")
    public RestBean<Object> resetPassword(@PathVariable Long id, @RequestBody ResetPasswordCommand command) {
        adminAppService.resetPassword(id, command);
        return RestBean.ok((Object) null, messageService.resolve("common.success"));
    }
}
