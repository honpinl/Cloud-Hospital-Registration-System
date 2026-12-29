package com.neusoft.his.controller;

import com.neusoft.his.app.RefundProgressAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.ResolveRefundExceptionCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.RefundExceptionVO;
import com.neusoft.his.vo.RefundProgressVO;
import org.springframework.web.bind.annotation.*;

/** P1-A FR-17：收费员查看模拟退费进度、模拟到账、处理异常复核队列。 */
@RestController
@RequestMapping("/api/staff")
@RequireRole(RoleCode.REGISTRATION_CASHIER)
public class RefundReviewController {
    private final RefundProgressAppService service;
    private final MessageService messageService;

    public RefundReviewController(RefundProgressAppService service, MessageService messageService) {
        this.service = service;
        this.messageService = messageService;
    }

    @GetMapping("/settlements/{id}/refund-progress")
    public RestBean<RefundProgressVO> progress(@PathVariable Long id) {
        return RestBean.ok(service.getStaffProgress(id), messageService.resolve("common.success"));
    }

    @PostMapping("/settlements/{id}/simulate-refund-arrival")
    public RestBean<RefundProgressVO> simulateArrival(@PathVariable Long id) {
        return RestBean.ok(service.simulateArrival(id), messageService.resolve("refund.arrival.simulated"));
    }

    @GetMapping("/refund-reviews")
    public RestBean<RefundExceptionVO> list(@RequestParam(required = false) String status) {
        return RestBean.ok(service.listStaffExceptions(status), messageService.resolve("common.success"));
    }

    @PostMapping("/refund-reviews/{id}/resolve")
    public RestBean<RefundExceptionVO> resolve(@PathVariable Long id,
                                               @RequestBody(required = false) ResolveRefundExceptionCommand command) {
        return RestBean.ok(service.resolveStaffException(id, command), messageService.resolve("refund.review.resolved"));
    }
}
