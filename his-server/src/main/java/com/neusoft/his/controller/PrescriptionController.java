package com.neusoft.his.controller;

import com.neusoft.his.app.PrescriptionAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.CreatePrescriptionsCommand;
import com.neusoft.his.dto.VoidPrescriptionCommand;
import com.neusoft.his.dto.ResubmitPrescriptionReviewCommand;
import com.neusoft.his.app.PrescriptionReviewAppService;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.DrugVO;
import com.neusoft.his.vo.PrescriptionVO;
import com.neusoft.his.vo.PrescriptionReviewVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 门诊医生开方、查看本人诊次处方、作废未缴费处方（FR-30/BR-18；仅 OUTPATIENT_DOCTOR）。 */
@RestController
@RequestMapping("/api/staff/prescriptions")
@RequireRole(RoleCode.OUTPATIENT_DOCTOR)
public class PrescriptionController {

    private final PrescriptionAppService prescriptionAppService;
    private final PrescriptionReviewAppService prescriptionReviewAppService;
    private final MessageService messageService;

    public PrescriptionController(PrescriptionAppService prescriptionAppService,
                                  PrescriptionReviewAppService prescriptionReviewAppService, MessageService messageService) {
        this.prescriptionAppService = prescriptionAppService;
        this.prescriptionReviewAppService = prescriptionReviewAppService;
        this.messageService = messageService;
    }

    /** 医疗端开药使用的只读启用药品目录；本接口不提供维护、定价或库存写操作。 */
    @GetMapping("/drugs")
    public RestBean<DrugVO> listEnabledDrugs() {
        return RestBean.ok(prescriptionAppService.listEnabledDrugs(),
                messageService.resolve("common.success"));
    }

    @GetMapping
    public RestBean<PrescriptionVO> list(@RequestParam Long registrationId) {
        return RestBean.ok(prescriptionAppService.listPrescriptions(registrationId),
                messageService.resolve("common.success"));
    }

    @PostMapping
    public RestBean<PrescriptionVO> create(@RequestBody(required = false) CreatePrescriptionsCommand command) {
        return RestBean.ok(prescriptionAppService.createPrescriptions(command),
                messageService.resolve("prescription.created"));
    }

    @PostMapping("/{prescriptionId}/void")
    public RestBean<PrescriptionVO> voidUnpaid(@PathVariable Long prescriptionId,
                                              @RequestBody(required = false) VoidPrescriptionCommand command) {
        VoidPrescriptionCommand canonical = new VoidPrescriptionCommand(prescriptionId,
                command == null ? null : command.reason());
        return RestBean.ok(prescriptionAppService.voidUnpaid(canonical),
                messageService.resolve("prescription.void.success"));
    }
    /** A2：药师退回后由开单医生填写回应并提交新的待审版本；不修改药品/剂量，不能重复提交非退回处方。 */
    @PostMapping("/{prescriptionId}/review/resubmit")
    public RestBean<PrescriptionReviewVO> resubmitReview(@PathVariable Long prescriptionId,
                                                         @RequestBody(required = false) ResubmitPrescriptionReviewCommand command) {
        return RestBean.ok(prescriptionReviewAppService.resubmit(prescriptionId, command),
                messageService.resolve("review.resubmitted"));
    }
    /** 医生端查看本人处方审方历史与退回件，首方待审/通过/退回均只读可见。 */
    @GetMapping("/reviews/mine")
    public RestBean<PrescriptionReviewVO> myReviews() {
        return RestBean.ok(prescriptionReviewAppService.listMine(), messageService.resolve("common.success"));
    }
}
