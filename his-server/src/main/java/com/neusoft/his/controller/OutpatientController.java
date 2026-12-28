package com.neusoft.his.controller;

import com.neusoft.his.app.OutpatientAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.AcceptRegistrationCommand;
import com.neusoft.his.dto.CompleteConsultationCommand;
import com.neusoft.his.dto.OutpatientVisitQuery;
import com.neusoft.his.dto.SaveMedicalRecordCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.MedicalRecordVO;
import com.neusoft.his.vo.OutpatientVisitVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 门诊医生：待诊、接诊、病历与结束就诊（FR-29；仅 OUTPATIENT_DOCTOR）。 */
@RestController
@RequestMapping("/api/staff/outpatient")
@RequireRole(RoleCode.OUTPATIENT_DOCTOR)
public class OutpatientController {

    private final OutpatientAppService outpatientAppService;
    private final MessageService messageService;

    public OutpatientController(OutpatientAppService outpatientAppService, MessageService messageService) {
        this.outpatientAppService = outpatientAppService;
        this.messageService = messageService;
    }

    @GetMapping("/visits/current")
    public RestBean<OutpatientVisitVO> listCurrentVisits(@RequestParam(required = false) String keyword) {
        return RestBean.ok(outpatientAppService.listCurrentVisits(new OutpatientVisitQuery(keyword)),
                messageService.resolve("common.success"));
    }

    @GetMapping("/visits/completed")
    public RestBean<OutpatientVisitVO> listCompletedVisits(@RequestParam(required = false) String keyword) {
        return RestBean.ok(outpatientAppService.listCompletedVisits(new OutpatientVisitQuery(keyword)),
                messageService.resolve("common.success"));
    }

    @PostMapping("/registrations/{registrationId}/accept")
    public RestBean<OutpatientVisitVO> accept(@PathVariable Long registrationId) {
        OutpatientVisitVO visit = outpatientAppService.acceptRegistration(
                new AcceptRegistrationCommand(registrationId));
        return RestBean.ok(visit, messageService.resolve("outpatient.accept.success"));
    }

    @GetMapping("/registrations/{registrationId}/medical-record")
    public RestBean<MedicalRecordVO> getMedicalRecord(@PathVariable Long registrationId) {
        return RestBean.ok(outpatientAppService.getMedicalRecord(registrationId),
                messageService.resolve("common.success"));
    }

    @PutMapping("/registrations/{registrationId}/medical-record")
    public RestBean<MedicalRecordVO> saveMedicalRecord(@PathVariable Long registrationId,
                                                       @RequestBody(required = false) SaveMedicalRecordCommand command) {
        if (command == null) {
            return RestBean.fail(400, messageService.resolve("generic.badRequest"));
        }
        SaveMedicalRecordCommand canonical = new SaveMedicalRecordCommand(registrationId,
                command.chiefComplaint(), command.presentIllness(), command.pastHistory(),
                command.preliminaryDiagnosis(), command.finalDiagnosis(), command.doctorAdvice());
        MedicalRecordVO saved = outpatientAppService.saveMedicalRecord(canonical);
        return RestBean.ok(saved, messageService.resolve("medicalRecord.saved"));
    }

    @PostMapping("/registrations/{registrationId}/complete")
    public RestBean<OutpatientVisitVO> complete(@PathVariable Long registrationId) {
        OutpatientVisitVO visit = outpatientAppService.completeConsultation(
                new CompleteConsultationCommand(registrationId));
        return RestBean.ok(visit, messageService.resolve("outpatient.complete.success"));
    }
}
