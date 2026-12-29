package com.neusoft.his.controller;

import com.neusoft.his.app.HospitalAppService;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.HospitalDetailVO;
import com.neusoft.his.vo.HospitalVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 公开院区导航（成都多院区）：列表（可带定位按直线距离排序）与院区详情/消息，游客可访问。 */
@RestController
@RequestMapping("/api/public/hospitals")
public class PublicHospitalController {

    private final HospitalAppService hospitalAppService;
    private final MessageService messageService;

    public PublicHospitalController(HospitalAppService hospitalAppService, MessageService messageService) {
        this.hospitalAppService = hospitalAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<HospitalVO> list(@RequestParam(required = false) Double lat,
                                     @RequestParam(required = false) Double lng) {
        return RestBean.ok(hospitalAppService.listHospitals(lat, lng), messageService.resolve("common.success"));
    }

    @GetMapping("/{id}")
    public RestBean<HospitalDetailVO> detail(@PathVariable Long id) {
        return RestBean.ok(hospitalAppService.getHospitalDetail(id), messageService.resolve("common.success"));
    }
}
