package com.neusoft.his.controller;

import com.neusoft.his.app.VisitGuideAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.VisitGuideVO;
import org.springframework.web.bind.annotation.*;

/** P1-A FR-16：本人挂号的模拟就医位置指引。 */
@RestController
@RequestMapping("/api/public/registrations")
@RequirePublic
public class PublicVisitGuideController {
    private final VisitGuideAppService service;
    private final MessageService messageService;

    public PublicVisitGuideController(VisitGuideAppService service, MessageService messageService) {
        this.service = service;
        this.messageService = messageService;
    }

    @GetMapping("/{id}/visit-guide")
    public RestBean<VisitGuideVO> guide(@PathVariable Long id) {
        return RestBean.ok(service.getForPublicRegistration(id), messageService.resolve("common.success"));
    }
}
