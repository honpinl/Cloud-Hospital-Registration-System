package com.neusoft.his.controller;

import com.neusoft.his.app.RefundProgressAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.dto.CreateRefundExceptionCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.RefundProgressVO;
import org.springframework.web.bind.annotation.*;

/** P1-A FR-17/NFR-07：本人退费进度与异常报告（模拟资金，无真实到账）。 */
@RestController
@RequestMapping("/api/public/me/settlements")
@RequirePublic
public class PublicRefundProgressController {
    private final RefundProgressAppService service;
    private final MessageService messageService;

    public PublicRefundProgressController(RefundProgressAppService service, MessageService messageService) {
        this.service = service;
        this.messageService = messageService;
    }

    @GetMapping("/{id}/refund-progress")
    public RestBean<RefundProgressVO> progress(@PathVariable Long id) {
        return RestBean.ok(service.getPublicProgress(id), messageService.resolve("common.success"));
    }

    @PostMapping("/{id}/refund-exceptions")
    public RestBean<RefundProgressVO> report(@PathVariable Long id,
                                             @RequestBody(required = false) CreateRefundExceptionCommand command) {
        return RestBean.ok(service.reportPublicException(id, command), messageService.resolve("refund.exception.reported"));
    }
}
