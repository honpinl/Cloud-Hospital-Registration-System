package com.neusoft.his.controller;

import com.neusoft.his.app.SettlementAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.SettlementVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 公众端查看本人及名下就诊人的费用与凭据（不提供线上支付：BR-11 线上预约不预付）。 */
@RestController
@RequestMapping("/api/public/me/settlements")
@RequirePublic
public class PublicSettlementController {

    private final SettlementAppService settlementAppService;
    private final MessageService messageService;

    public PublicSettlementController(SettlementAppService settlementAppService, MessageService messageService) {
        this.settlementAppService = settlementAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<SettlementVO> list() {
        return RestBean.ok(settlementAppService.listPublic(), messageService.resolve("common.success"));
    }

    @GetMapping("/{id}")
    public RestBean<SettlementVO> detail(@PathVariable Long id) {
        return RestBean.ok(settlementAppService.getPublicDetail(id), messageService.resolve("common.success"));
    }
}
