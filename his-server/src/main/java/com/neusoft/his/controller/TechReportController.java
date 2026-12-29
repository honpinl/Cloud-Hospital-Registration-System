package com.neusoft.his.controller;

import com.neusoft.his.app.TechReportAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.AcknowledgeReportAlertCommand;
import com.neusoft.his.dto.CreateTechReportCommand;
import com.neusoft.his.dto.ReviewTechReportCommand;
import com.neusoft.his.dto.SaveTechReportDraftCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.ReportAlertVO;
import com.neusoft.his.vo.ReportEventVO;
import com.neusoft.his.vo.ReportOrderVO;
import com.neusoft.his.vo.TechReportVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** A1 报告中心：四类医疗角色共用入口，具体新建/审核/异常确认由AppService按角色+归属再守卫。 */
@RestController
@RequestMapping("/api/staff/reports")
@RequireRole({RoleCode.OUTPATIENT_DOCTOR, RoleCode.CHECK_DOCTOR, RoleCode.LAB_DOCTOR, RoleCode.TREATMENT_DOCTOR})
public class TechReportController {
    private final TechReportAppService reportAppService;
    private final MessageService messageService;

    public TechReportController(TechReportAppService reportAppService, MessageService messageService) {
        this.reportAppService = reportAppService;
        this.messageService = messageService;
    }

    @GetMapping("/orders")
    public RestBean<ReportOrderVO> orders() {
        List<ReportOrderVO> rows = reportAppService.listOrders();
        return RestBean.okPage(rows, rows.size(), messageService.resolve("common.success"));
    }

    @GetMapping("/alerts")
    public RestBean<ReportAlertVO> alerts(@RequestParam(required = false) String status) {
        List<ReportAlertVO> rows = reportAppService.listAlerts(status);
        return RestBean.okPage(rows, rows.size(), messageService.resolve("common.success"));
    }

    @GetMapping("/{id}/events")
    public RestBean<ReportEventVO> events(@PathVariable Long id) {
        List<ReportEventVO> rows = reportAppService.listEvents(id);
        return RestBean.okPage(rows, rows.size(), messageService.resolve("common.success"));
    }

    @PostMapping
    public RestBean<TechReportVO> create(@RequestBody CreateTechReportCommand command) {
        return RestBean.ok(reportAppService.createDraft(command), messageService.resolve("report.created"));
    }

    @PutMapping("/{id}")
    public RestBean<TechReportVO> update(@PathVariable Long id, @RequestBody SaveTechReportDraftCommand command) {
        return RestBean.ok(reportAppService.updateDraft(id, command), messageService.resolve("report.draftSaved"));
    }

    @PostMapping("/{id}/submit")
    public RestBean<TechReportVO> submit(@PathVariable Long id) {
        return RestBean.ok(reportAppService.submit(id), messageService.resolve("report.submitted"));
    }

    @PostMapping("/{id}/review")
    public RestBean<TechReportVO> review(@PathVariable Long id, @RequestBody ReviewTechReportCommand command) {
        TechReportVO report = reportAppService.review(id, command);
        return RestBean.ok(report, messageService.resolve("PUBLISHED".equals(report.status()) ? "report.published" : "report.returned"));
    }

    @PostMapping("/alerts/{id}/acknowledge")
    public RestBean<ReportAlertVO> acknowledge(@PathVariable Long id, @RequestBody AcknowledgeReportAlertCommand command) {
        return RestBean.ok(reportAppService.acknowledgeAlert(id, command), messageService.resolve("report.alert.acknowledged"));
    }
}
