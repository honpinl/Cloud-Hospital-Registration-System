package com.neusoft.his.controller;

import com.neusoft.his.app.TechOrderAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.CompleteTechOrderCommand;
import com.neusoft.his.dto.CreateTechOrdersCommand;
import com.neusoft.his.dto.SaveTechResultDraftCommand;
import com.neusoft.his.dto.VoidTechOrderCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.BusinessLogVO;
import com.neusoft.his.vo.TechOrderVO;
import com.neusoft.his.vo.TechRefundEligibilityVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 医技域控制器（李陈继主责）：/api/staff/tech-orders。
 * 状态由 TechOrder 聚合根与 TechOrderAppService 守卫；Controller 只做角色路由与 RestBean 包装。
 */
@RestController
@RequestMapping("/api/staff/tech-orders")
public class TechOrderController {

    private final TechOrderAppService techOrderAppService;
    private final MessageService messageService;

    public TechOrderController(TechOrderAppService techOrderAppService, MessageService messageService) {
        this.techOrderAppService = techOrderAppService;
        this.messageService = messageService;
    }

    /** 开立医技申请（FR-30）：仅门诊医生，且为本人接诊中的挂号单。 */
    @PostMapping
    @RequireRole(RoleCode.OUTPATIENT_DOCTOR)
    public RestBean<TechOrderVO> createOrders(@RequestBody CreateTechOrdersCommand command) {
        List<TechOrderVO> created = techOrderAppService.createOrders(command);
        return RestBean.ok(created, messageService.resolve("tech.order.created", created.size()));
    }

    /** 作废未缴费申请：仅开立医生本人，且诊次仍在就诊中。 */
    @PostMapping("/{techOrderId}/void")
    @RequireRole(RoleCode.OUTPATIENT_DOCTOR)
    public RestBean<TechOrderVO> voidUnpaid(@PathVariable Long techOrderId,
                                            @RequestBody(required = false) VoidTechOrderCommand command) {
        return RestBean.ok(techOrderAppService.voidUnpaid(techOrderId, command),
                messageService.resolve("tech.order.voided"));
    }

    /** 记录实际开始执行事实（BR-07）：本科室、本类型、待执行且尚未开始。 */
    @PostMapping("/{techOrderId}/start-execution")
    @RequireRole({RoleCode.CHECK_DOCTOR, RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
    public RestBean<TechOrderVO> startExecution(@PathVariable Long techOrderId) {
        return RestBean.ok(techOrderAppService.startExecution(techOrderId),
                messageService.resolve("tech.order.started"));
    }

    /** 保存结果草稿：状态仍为待执行，不设置 startedAt，不向门诊医生展示。 */
    @PutMapping("/{techOrderId}/result-draft")
    @RequireRole({RoleCode.CHECK_DOCTOR, RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
    public RestBean<TechOrderVO> saveResultDraft(@PathVariable Long techOrderId,
                                                 @RequestBody SaveTechResultDraftCommand command) {
        return RestBean.ok(techOrderAppService.saveResultDraft(techOrderId, command),
                messageService.resolve("tech.result.draft_saved"));
    }

    /** 提交正式结果并完成：要求已记录开始执行，完成后只读。 */
    @PostMapping("/{techOrderId}/complete")
    @RequireRole({RoleCode.CHECK_DOCTOR, RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
    public RestBean<TechOrderVO> completeOrder(@PathVariable Long techOrderId,
                                               @RequestBody CompleteTechOrderCommand command) {
        return RestBean.ok(techOrderAppService.completeOrder(techOrderId, command),
                messageService.resolve("tech.result.completed"));
    }

    /** 医技工作台列表：后端强制本科室、本类型与状态。 */
    @GetMapping("/worklist")
    @RequireRole({RoleCode.CHECK_DOCTOR, RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
    public RestBean<TechOrderVO> worklist(@RequestParam(required = false, defaultValue = "pending") String view) {
        return RestBean.ok(techOrderAppService.listWorklist(view), messageService.resolve("common.success"));
    }

    /** 医生查看本人接诊患者的医技申请与仅完成的正式结果（草稿恒为 null）。 */
    @GetMapping
    @RequireRole(RoleCode.OUTPATIENT_DOCTOR)
    public RestBean<TechOrderVO> listForDoctor(@RequestParam Long registrationId) {
        return RestBean.ok(techOrderAppService.listOrdersForDoctor(registrationId),
                messageService.resolve("common.success"));
    }

    /** 详情：医技角色本科室本类型；门诊医生本人接诊患者（去草稿）。 */
    @GetMapping("/{techOrderId}")
    @RequireRole({RoleCode.OUTPATIENT_DOCTOR, RoleCode.CHECK_DOCTOR, RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
    public RestBean<TechOrderVO> detail(@PathVariable Long techOrderId) {
        return RestBean.ok(techOrderAppService.getDetail(techOrderId), messageService.resolve("common.success"));
    }

    /** 只追加审计留痕：本科室本类型医技角色、本人接诊医生、ROOT 只读。 */
    @GetMapping("/{techOrderId}/logs")
    @RequireRole({RoleCode.ROOT, RoleCode.OUTPATIENT_DOCTOR, RoleCode.CHECK_DOCTOR,
            RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
    public RestBean<BusinessLogVO> logs(@PathVariable Long techOrderId) {
        return RestBean.ok(techOrderAppService.listLogs(techOrderId), messageService.resolve("common.success"));
    }

    /** 退费资格只读校验：仅收费员。 */
    @GetMapping("/{techOrderId}/refund-eligibility")
    @RequireRole(RoleCode.REGISTRATION_CASHIER)
    public RestBean<TechRefundEligibilityVO> refundEligibility(@PathVariable Long techOrderId) {
        return RestBean.ok(techOrderAppService.checkRefundEligibility(techOrderId),
                messageService.resolve("common.success"));
    }
}
