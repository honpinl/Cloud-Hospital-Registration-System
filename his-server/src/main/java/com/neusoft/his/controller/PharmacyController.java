package com.neusoft.his.controller;

import com.neusoft.his.app.PharmacyAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.AcceptReturnCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.BusinessLogVO;
import com.neusoft.his.vo.PrescriptionVO;
import com.neusoft.his.vo.ReturnOrderVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 药房域控制器（张鹏飞主责）：/api/staff/pharmacy/**，仅药房管理员（PHARMACIST）可访问。
 * 发药（FR-32）与退药核收（BR-08 第一阶段）由 PharmacyAppService 事务编排；
 * 药房不办理退费：退药退费由收费员调用 POST /api/staff/return-orders/{id}/refund 完成（第二阶段事务）。
 */
@RestController
@RequestMapping("/api/staff/pharmacy")
@RequireRole(RoleCode.PHARMACIST)
public class PharmacyController {

    private final PharmacyAppService pharmacyAppService;
    private final MessageService messageService;

    public PharmacyController(PharmacyAppService pharmacyAppService, MessageService messageService) {
        this.pharmacyAppService = pharmacyAppService;
        this.messageService = messageService;
    }

    /** 处方列表：status=WAIT_DISPENSE（待发药）/ DISPENSED（已发药，可核收退药）等；keyword 匹配处方号/挂号号/患者。 */
    @GetMapping("/prescriptions")
    public RestBean<PrescriptionVO> listPrescriptions(@RequestParam(required = false) String status,
                                                      @RequestParam(required = false) String keyword) {
        return RestBean.ok(pharmacyAppService.listPrescriptions(status, keyword), messageService.resolve("common.success"));
    }

    @GetMapping("/prescriptions/{prescriptionId}")
    public RestBean<PrescriptionVO> getPrescription(@PathVariable Long prescriptionId) {
        return RestBean.ok(pharmacyAppService.getPrescription(prescriptionId), messageService.resolve("common.success"));
    }

    /** 发药（FR-32）：仅已缴费待发药处方；库存不足整单拒绝，不扣减任何库存。 */
    @PostMapping("/prescriptions/{prescriptionId}/dispense")
    public RestBean<PrescriptionVO> dispense(@PathVariable Long prescriptionId) {
        return RestBean.ok(pharmacyAppService.dispense(prescriptionId), messageService.resolve("pharmacy.dispensed"));
    }

    /** 退药核收（BR-08 第一阶段）：只回补库存并生成待退费退药单，处方保持已发药，不退款。 */
    @PostMapping("/prescriptions/{prescriptionId}/return")
    public RestBean<ReturnOrderVO> acceptReturn(@PathVariable Long prescriptionId,
                                                @RequestBody(required = false) AcceptReturnCommand command) {
        return RestBean.ok(pharmacyAppService.acceptReturn(prescriptionId, command),
                messageService.resolve("pharmacy.return.accepted"));
    }

    @GetMapping("/prescriptions/{prescriptionId}/logs")
    public RestBean<BusinessLogVO> prescriptionLogs(@PathVariable Long prescriptionId) {
        return RestBean.ok(pharmacyAppService.listPrescriptionLogs(prescriptionId), messageService.resolve("common.success"));
    }

    /** 退药单列表：status=WAIT_REFUND（待收费员退费）/ COMPLETED（已完成）。 */
    @GetMapping("/return-orders")
    public RestBean<ReturnOrderVO> listReturnOrders(@RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String keyword) {
        return RestBean.ok(pharmacyAppService.listReturnOrders(status, keyword), messageService.resolve("common.success"));
    }

    @GetMapping("/return-orders/{returnOrderId}")
    public RestBean<ReturnOrderVO> getReturnOrder(@PathVariable Long returnOrderId) {
        return RestBean.ok(pharmacyAppService.getReturnOrder(returnOrderId), messageService.resolve("common.success"));
    }

    @GetMapping("/return-orders/{returnOrderId}/logs")
    public RestBean<BusinessLogVO> returnOrderLogs(@PathVariable Long returnOrderId) {
        return RestBean.ok(pharmacyAppService.listReturnOrderLogs(returnOrderId), messageService.resolve("common.success"));
    }
}
