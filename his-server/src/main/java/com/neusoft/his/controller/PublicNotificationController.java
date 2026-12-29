package com.neusoft.his.controller;

import com.neusoft.his.app.SimulatedNotificationService;
import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.SmsNotificationVO;
import org.springframework.web.bind.annotation.*;

/** P1-A FR-19：当前公众账号自己的模拟短信发送记录。 */
@RestController
@RequestMapping("/api/public/notifications")
@RequirePublic
public class PublicNotificationController {
    private final SimulatedNotificationService notificationService;
    private final MessageService messageService;

    public PublicNotificationController(SimulatedNotificationService notificationService, MessageService messageService) {
        this.notificationService = notificationService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<SmsNotificationVO> list() {
        Long accountId = AuthContext.requirePublic().getId();
        return RestBean.ok(notificationService.listForPublicAccount(accountId), messageService.resolve("common.success"));
    }
}
