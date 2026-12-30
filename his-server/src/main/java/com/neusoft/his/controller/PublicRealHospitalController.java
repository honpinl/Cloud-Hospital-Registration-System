package com.neusoft.his.controller;

import com.neusoft.his.app.RealHospitalAppService;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.RealHospitalDetailVO;
import com.neusoft.his.vo.RealHospitalVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 龙泉驿区真实医院参考（二乙及以上）：官方公开医院、科室与院内位置（含教学模拟可预约科室关联），游客可访问，仅作就医指引。 */
@RestController
@RequestMapping("/api/public/real-hospitals")
public class PublicRealHospitalController {

    private final RealHospitalAppService realHospitalAppService;
    private final MessageService messageService;

    public PublicRealHospitalController(RealHospitalAppService realHospitalAppService, MessageService messageService) {
        this.realHospitalAppService = realHospitalAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<RealHospitalVO> list(@RequestParam(required = false) Double lat,
                                         @RequestParam(required = false) Double lng) {
        return RestBean.ok(realHospitalAppService.list(lat, lng), messageService.resolve("common.success"));
    }

    @GetMapping("/{id}")
    public RestBean<RealHospitalDetailVO> detail(@PathVariable Long id) {
        return RestBean.ok(realHospitalAppService.detail(id), messageService.resolve("common.success"));
    }
}
