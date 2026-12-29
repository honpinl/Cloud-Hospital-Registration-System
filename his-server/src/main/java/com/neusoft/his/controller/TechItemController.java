package com.neusoft.his.controller;

import com.neusoft.his.app.TechItemAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.TechOrderType;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.TechItemVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 医技项目字典入口（FR-01/05/30/31依赖）。
 * P1-B教学候选：FR-28维护写接口仅ROOT显式授权，普通医生仍只读；属待确认口径，不声称AP-02已正式确认。
 */
@RestController
@RequestMapping("/api/staff/tech-items")
public class TechItemController {

    private final TechItemAppService techItemAppService;
    private final MessageService messageService;

    public TechItemController(TechItemAppService techItemAppService, MessageService messageService) {
        this.techItemAppService = techItemAppService;
        this.messageService = messageService;
    }

    @GetMapping
    @RequireRole({RoleCode.ROOT, RoleCode.OUTPATIENT_DOCTOR, RoleCode.CHECK_DOCTOR,
            RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
    public RestBean<TechItemVO> list(@RequestParam(required = false) TechOrderType techType,
                                     @RequestParam(required = false) String keyword) {
        List<TechItemVO> items = techItemAppService.listEnabled(techType, keyword);
        return RestBean.ok(items, messageService.resolve("common.success"));
    }

    @GetMapping("/admin/all")
    @RequireRole(RoleCode.ROOT)
    public RestBean<TechItemVO> listAllForAdmin() {
        return RestBean.ok(techItemAppService.listAllForAdmin(), messageService.resolve("common.success"));
    }

    @PostMapping
    @RequireRole(RoleCode.ROOT)
    public RestBean<TechItemVO> create(@RequestBody TechItemAppService.TechItemAdminCommand command) {
        return RestBean.ok(techItemAppService.createForAdmin(command), messageService.resolve("tech.item.admin.created"));
    }

    @PutMapping("/{id}")
    @RequireRole(RoleCode.ROOT)
    public RestBean<TechItemVO> update(@PathVariable Long id, @RequestBody TechItemAppService.TechItemAdminCommand command) {
        return RestBean.ok(techItemAppService.updateForAdmin(id, command), messageService.resolve("tech.item.admin.updated"));
    }
}
