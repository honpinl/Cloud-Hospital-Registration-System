package com.neusoft.his.controller;

import com.neusoft.his.app.P1bAppService;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * P1-B公开规则说明：游客和患者都可以读取当前真正生效的教学候选参数。
 * 只返回规则，不返回任何患者分值、爽约记录或替诊个人数据；个人数据接口仍要求登录本人。
 */
@RestController
@RequestMapping("/api/public/p1b")
public class P1bRulesController {
    private final P1bAppService service;
    private final MessageService messages;
    public P1bRulesController(P1bAppService service, MessageService messages) { this.service = service; this.messages = messages; }

    @GetMapping("/rules")
    public RestBean<P1bAppService.PolicyVO> rules() {
        return RestBean.ok(service.policy(), messages.resolve("common.success"));
    }
}
