package com.neusoft.his.controller;

import com.neusoft.his.app.SettlementAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.CancelSettlementCommand;
import com.neusoft.his.dto.PaySettlementCommand;
import com.neusoft.his.dto.RefundSettlementCommand;
import com.neusoft.his.dto.SendEmailReceiptCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.ReceiptVO;
import com.neusoft.his.vo.SettlementVO;
import org.springframework.web.bind.annotation.*;

/** 收费、退费与凭据（FR-04~06/08/09/11/12/20；BR-03/06/07/10/18）。 */
@RestController
@RequestMapping("/api/staff/settlements")
@RequireRole(RoleCode.REGISTRATION_CASHIER)
public class CashierSettlementController {

    private final SettlementAppService settlementAppService;
    private final MessageService messageService;

    public CashierSettlementController(SettlementAppService settlementAppService, MessageService messageService) {
        this.settlementAppService = settlementAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<SettlementVO> list(@RequestParam(required = false) String status,
                                       @RequestParam(required = false) String sourceType,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) Long registrationId) {
        return RestBean.ok(settlementAppService.listStaff(status, sourceType, keyword, registrationId),
                messageService.resolve("common.success"));
    }

    @GetMapping("/{id}")
    public RestBean<SettlementVO> detail(@PathVariable Long id) {
        return RestBean.ok(settlementAppService.getStaffDetail(id), messageService.resolve("common.success"));
    }

    @PostMapping("/{id}/pay")
    public RestBean<SettlementVO> pay(@PathVariable Long id, @RequestBody PaySettlementCommand command) {
        return RestBean.ok(settlementAppService.pay(id, command), messageService.resolve("settlement.paid"));
    }

    @PostMapping("/{id}/cancel")
    public RestBean<SettlementVO> cancel(@PathVariable Long id,
                                         @RequestBody(required = false) CancelSettlementCommand command) {
        return RestBean.ok(settlementAppService.cancel(id, command), messageService.resolve("settlement.cancelled"));
    }

    @PostMapping("/{id}/refund")
    public RestBean<SettlementVO> refund(@PathVariable Long id, @RequestBody RefundSettlementCommand command) {
        return RestBean.ok(settlementAppService.refund(id, command), messageService.resolve("settlement.refund.success"));
    }

    @PostMapping("/{id}/receipt/email")
    public RestBean<ReceiptVO> sendEmail(@PathVariable Long id,
                                         @RequestBody(required = false) SendEmailReceiptCommand command) {
        ReceiptVO receipt = settlementAppService.sendEmailReceipt(id, command);
        String masked = receipt.recipientEmailMasked();
        return RestBean.ok(receipt, messageService.resolve("settlement.email.sent", masked));
    }
}
