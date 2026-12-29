package com.neusoft.his.controller;

import com.neusoft.his.app.AftercareReadAppService;
import com.neusoft.his.auth.RequirePublic;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.AftercareVisitDetailVO;
import com.neusoft.his.vo.AftercareVisitSummaryVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * P1-D0 患者诊后只读记录。没有POST/PUT/DELETE，不产生任何业务写入。
 * 仅挂公众通道；员工令牌由现有认证拦截器拒绝。
 */
@RestController
@RequestMapping("/api/public/me/visits")
@RequirePublic
public class PublicAftercareController {

    private final AftercareReadAppService aftercareReadAppService;
    private final MessageService messageService;

    public PublicAftercareController(AftercareReadAppService aftercareReadAppService, MessageService messageService) {
        this.aftercareReadAppService = aftercareReadAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<AftercareVisitSummaryVO> list() {
        List<AftercareVisitSummaryVO> visits = aftercareReadAppService.listMyVisits();
        return RestBean.okPage(visits, visits.size(), messageService.resolve("common.success"));
    }

    @GetMapping("/{registrationId}")
    public RestBean<AftercareVisitDetailVO> detail(@PathVariable Long registrationId) {
        return RestBean.ok(aftercareReadAppService.getMyVisit(registrationId), messageService.resolve("common.success"));
    }
}
