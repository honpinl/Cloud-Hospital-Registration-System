package com.neusoft.his.controller;

import com.neusoft.his.app.TechItemAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.TechOrderType;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.TechItemVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 医技项目字典只读入口（FR-01/05/30/31 依赖）。
 * 完整维护（新增/改价/停用）属 P1-B FR-28，且 AP-02 未确认前不提供任何写接口。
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
}
