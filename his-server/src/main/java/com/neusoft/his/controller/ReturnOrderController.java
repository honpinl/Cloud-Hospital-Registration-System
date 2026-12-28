package com.neusoft.his.controller;

import com.neusoft.his.app.SettlementAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.RefundReturnOrderCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.SettlementVO;
import org.springframework.web.bind.annotation.*;

/**
 * 退药单退费入口（WF-PHA-03，收费员）。药房核收退药单由张鹏飞在药房域实现并生成 WAIT_REFUND 记录；
 * 本接口只完成收费员联动退费，核收与退费是两个事务（BR-08）。
 */
@RestController
@RequestMapping("/api/staff/return-orders")
public class ReturnOrderController {

    private final SettlementAppService settlementAppService;
    private final MessageService messageService;

    public ReturnOrderController(SettlementAppService settlementAppService, MessageService messageService) {
        this.settlementAppService = settlementAppService;
        this.messageService = messageService;
    }

    @PostMapping("/{returnOrderId}/refund")
    @RequireRole(RoleCode.REGISTRATION_CASHIER)
    public RestBean<SettlementVO> refund(@PathVariable Long returnOrderId,
                                         @RequestBody(required = false) RefundReturnOrderCommand command) {
        return RestBean.ok(settlementAppService.refundReturnOrder(returnOrderId, command),
                messageService.resolve("settlement.returnOrder.success"));
    }
}
