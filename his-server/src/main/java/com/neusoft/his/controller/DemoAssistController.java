package com.neusoft.his.controller;

import com.neusoft.his.app.MedicalCardDemoService;
import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.MedicalCardReadCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.IdCardDemoVO;
import com.neusoft.his.vo.MedicalCardReadVO;
import org.springframework.web.bind.annotation.*;

/** P1-A FR-35/36：收费窗口的身份证、医保卡模拟外设。仅固定虚构数据，不接真实设备/医保网络。 */
@RestController
@RequestMapping("/api/staff/demo")
@RequireRole(RoleCode.REGISTRATION_CASHIER)
public class DemoAssistController {
    private final MedicalCardDemoService medicalCardDemoService;
    private final MessageService messageService;

    public DemoAssistController(MedicalCardDemoService medicalCardDemoService, MessageService messageService) {
        this.medicalCardDemoService = medicalCardDemoService;
        this.messageService = messageService;
    }

    @PostMapping("/id-card/read")
    public RestBean<IdCardDemoVO> readIdCard() {
        AuthContext.requireStaff();
        IdCardDemoVO data = new IdCardDemoVO(true, true, "林晓岚", "ID_CARD", "ID-DEMO-20261228-0001",
                "13800002026", "FEMALE", "1992-06-18", "教学模拟地址：东软云医院示教院区", "Demo address: teaching campus only",
                "demo.idCard.success");
        return RestBean.ok(data, messageService.resolve("demo.idCard.success"));
    }

    @PostMapping("/medical-card/read")
    public RestBean<MedicalCardReadVO> readMedicalCard(@RequestBody(required = false) MedicalCardReadCommand command) {
        Long cashierId = AuthContext.requireStaff().getId();
        MedicalCardReadVO result = medicalCardDemoService.read(cashierId, command == null ? null : command.scenario());
        return RestBean.ok(result, messageService.resolve(result.messageKey()));
    }
}
