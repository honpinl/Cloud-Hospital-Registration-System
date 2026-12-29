package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.ReportAbnormalFlag;
import com.neusoft.his.common.enums.ReportStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.TechOrderStatus;
import com.neusoft.his.common.enums.TechOrderType;
import com.neusoft.his.domain.TechOrder;
import com.neusoft.his.domain.TechReport;
import com.neusoft.his.domain.TechReportAlert;
import com.neusoft.his.domain.TechReportEvent;
import com.neusoft.his.dto.AcknowledgeReportAlertCommand;
import com.neusoft.his.dto.CreateTechReportCommand;
import com.neusoft.his.dto.ReportRowCommand;
import com.neusoft.his.dto.ReviewTechReportCommand;
import com.neusoft.his.dto.SaveTechReportDraftCommand;
import com.neusoft.his.mapper.TechOrderMapper;
import com.neusoft.his.mapper.TechReportMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.ReportAlertVO;
import com.neusoft.his.vo.ReportEventVO;
import com.neusoft.his.vo.ReportOrderVO;
import com.neusoft.his.vo.ReportRowVO;
import com.neusoft.his.vo.TechOrderVO;
import com.neusoft.his.vo.TechReportVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A1 报告版本/审核发布/异常回传。
 * 与既有医技执行生命周期正交：只对已 COMPLETED 的医技单追加患者版报告；
 * 不修改收费、退费、发药、库存、挂号或原 result_content。
 * 作者=CHECK_DOCTOR/LAB_DOCTOR/TREATMENT_DOCTOR（须匹配类型与执行科室）；审核/异常确认=开单的 OUTPATIENT_DOCTOR。
 */
@Service
public class TechReportAppService {

    private static final String PENDING = "PENDING";
    private static final int MAX_TEXT = 2000;
    private static final int MAX_ROWS = 30;

    private final TechReportMapper reportMapper;
    private final TechOrderMapper techOrderMapper;
    private final ObjectMapper objectMapper;

    public TechReportAppService(TechReportMapper reportMapper, TechOrderMapper techOrderMapper, ObjectMapper objectMapper) {
        this.reportMapper = reportMapper;
        this.techOrderMapper = techOrderMapper;
        this.objectMapper = objectMapper;
    }

    /** 报告中心工作列表：执行域医生看本域已完成单，门诊医生看本人开单的已完成单；都附带所有历史版本。 */
    @Transactional(readOnly = true)
    public List<ReportOrderVO> listOrders() {
        AuthPrincipal operator = AuthContext.requireStaff();
        List<TechOrderVO> orders;
        if (operator.getRoleCode() == RoleCode.OUTPATIENT_DOCTOR) {
            orders = techOrderMapper.listCompletedByDoctor(operator.getId());
        } else {
            TechOrderType type = requireAuthorType(operator);
            if (operator.getDepartmentId() == null) {
                return List.of();
            }
            orders = techOrderMapper.listWorklist(type.name(), operator.getDepartmentId(), TechOrderStatus.COMPLETED.name());
        }
        List<ReportOrderVO> result = new ArrayList<>();
        for (TechOrderVO order : orders) {
            List<TechReportVO> reports = reportMapper.listByOrderId(order.getId()).stream().map(this::toReportVO).toList();
            result.add(new ReportOrderVO(order.getId(), order.getOrderNo(), order.getRegistrationId(),
                    order.getPatientName(), order.getTechType(), order.getExecutingDepartmentName(),
                    order.getExecutingDepartmentNameEn(), order.getCompletedAt(), order.getResultContent(), reports));
        }
        return result;
    }

    /** 仅开单门诊医生可新建草稿；草稿必须基于已经正式完成、类型/科室匹配的医技单。 */
    @Transactional
    public TechReportVO createDraft(CreateTechReportCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (command == null || command.techOrderId() == null) {
            throw BusinessException.badRequest("report.content.invalid");
        }
        TechOrder order = techOrderMapper.selectByIdForUpdate(command.techOrderId());
        if (order == null) {
            throw BusinessException.forbidden("report.order.notFound");
        }
        requireAuthorScope(operator, order);
        if (order.getStatus() != TechOrderStatus.COMPLETED) {
            throw BusinessException.badRequest("report.order.notCompleted");
        }
        List<TechReport> existing = reportMapper.listByOrderId(order.getId());
        if (existing.stream().anyMatch(r -> r.getStatus() == ReportStatus.DRAFT || r.getStatus() == ReportStatus.SUBMITTED)) {
            throw BusinessException.conflict("report.activeExists");
        }
        if (reportMapper.selectPendingAlertByOrderId(order.getId()) != null) {
            throw BusinessException.conflict("report.alertPending");
        }
        List<ReportRowCommand> rows = normalizeRows(command.rows());
        String title = required(command.reportTitle(), "report.title.invalid", 200);
        String findings = required(command.findings(), "report.findings.invalid", MAX_TEXT);
        String conclusion = required(command.conclusion(), "report.conclusion.invalid", MAX_TEXT);
        int next = Math.max(reportMapper.selectMaxVersion(order.getId()), 0) + 1;
        LocalDateTime now = LocalDateTime.now();
        TechReport report = new TechReport();
        report.setTechOrderId(order.getId());
        report.setVersionNo(next);
        report.setStatus(ReportStatus.DRAFT);
        report.setReportTitle(title);
        report.setFindings(findings);
        report.setConclusion(conclusion);
        report.setStructuredJson(jsonRows(rows));
        report.setCreatedBy(operator.getId());
        report.setCreatedAt(now);
        report.setUpdatedBy(operator.getId());
        report.setUpdatedAt(now);
        reportMapper.insert(report);
        event(report, "CREATE_DRAFT", null, ReportStatus.DRAFT, operator, null);
        return toReportVO(report);
    }

    /** 仅DRAFT允许保存，且仍须匹配医技单的类型/执行科室；不覆盖已提交/退回/发布版本。 */
    @Transactional
    public TechReportVO updateDraft(Long id, SaveTechReportDraftCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechReport report = lockReport(id);
        TechOrder order = requireOrder(report.getTechOrderId());
        requireAuthorScope(operator, order);
        if (report.getStatus() != ReportStatus.DRAFT) {
            throw BusinessException.conflict("report.notDraft");
        }
        if (command == null) {
            throw BusinessException.badRequest("report.content.invalid");
        }
        List<ReportRowCommand> rows = normalizeRows(command.rows());
        report.setReportTitle(required(command.reportTitle(), "report.title.invalid", 200));
        report.setFindings(required(command.findings(), "report.findings.invalid", MAX_TEXT));
        report.setConclusion(required(command.conclusion(), "report.conclusion.invalid", MAX_TEXT));
        report.setStructuredJson(jsonRows(rows));
        report.setUpdatedBy(operator.getId());
        report.setUpdatedAt(LocalDateTime.now());
        if (reportMapper.updateDraft(report) != 1) {
            throw BusinessException.conflict("report.stateChanged");
        }
        return toReportVO(report);
    }

    /** 提交审核：内容已在每次保存校验；提交后作者不可修改，只能由开单门诊医生审核/退回。 */
    @Transactional
    public TechReportVO submit(Long id) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechReport report = lockReport(id);
        requireAuthorScope(operator, requireOrder(report.getTechOrderId()));
        if (report.getStatus() != ReportStatus.DRAFT) {
            throw BusinessException.conflict("report.notDraft");
        }
        LocalDateTime now = LocalDateTime.now();
        report.setSubmittedBy(operator.getId());
        report.setSubmittedAt(now);
        report.setUpdatedBy(operator.getId());
        report.setUpdatedAt(now);
        if (reportMapper.submit(report) != 1) {
            throw BusinessException.conflict("report.stateChanged");
        }
        report.setStatus(ReportStatus.SUBMITTED);
        event(report, "SUBMIT", ReportStatus.DRAFT, ReportStatus.SUBMITTED, operator, null);
        return toReportVO(report);
    }

    /** 开单门诊医生审核：通过即发布；有CRITICAL项则同时生成待确认异常。退回为终态，需新建版本。 */
    @Transactional
    public TechReportVO review(Long id, ReviewTechReportCommand command) {
        AuthPrincipal operator = requireDoctor();
        TechReport report = lockReport(id);
        TechOrder order = requireOrder(report.getTechOrderId());
        if (!operator.getId().equals(order.getPrescribingDoctorId())) {
            throw BusinessException.forbidden("report.doctor.notOwner");
        }
        if (report.getStatus() != ReportStatus.SUBMITTED || command == null) {
            throw BusinessException.conflict("report.notSubmitted");
        }
        String decision = command.decision() == null ? "" : command.decision().trim().toUpperCase(Locale.ROOT);
        if (!"APPROVE".equals(decision) && !"RETURN".equals(decision)) {
            throw BusinessException.badRequest("report.decision.invalid");
        }
        String comment = optional(command.comment(), 500, "report.comment.tooLong");
        if ("RETURN".equals(decision) && comment == null) {
            throw BusinessException.badRequest("report.return.commentRequired");
        }
        LocalDateTime now = LocalDateTime.now();
        report.setReviewedBy(operator.getId());
        report.setReviewedAt(now);
        report.setReviewComment(comment);
        report.setUpdatedBy(operator.getId());
        report.setUpdatedAt(now);
        if ("RETURN".equals(decision)) {
            if (reportMapper.returnForRevision(report) != 1) {
                throw BusinessException.conflict("report.stateChanged");
            }
            report.setStatus(ReportStatus.RETURNED);
            event(report, "RETURN", ReportStatus.SUBMITTED, ReportStatus.RETURNED, operator, comment);
            return toReportVO(report);
        }
        TechReport previous = reportMapper.selectPublishedByOrderId(order.getId());
        if (previous != null) {
            if (reportMapper.supersedePublished(order.getId(), report.getId()) != 1) {
                throw BusinessException.conflict("report.stateChanged");
            }
            previous.setStatus(ReportStatus.SUPERSEDED);
            event(previous, "SUPERSEDE", ReportStatus.PUBLISHED, ReportStatus.SUPERSEDED, operator, "新版第" + report.getVersionNo() + "版发布");
        }
        report.setPublishedBy(operator.getId());
        report.setPublishedAt(now);
        if (reportMapper.publish(report) != 1) {
            throw BusinessException.conflict("report.stateChanged");
        }
        report.setStatus(ReportStatus.PUBLISHED);
        event(report, "PUBLISH", ReportStatus.SUBMITTED, ReportStatus.PUBLISHED, operator, comment);
        if (isCritical(report)) {
            TechReportAlert alert = new TechReportAlert();
            alert.setReportId(report.getId());
            alert.setTechOrderId(report.getTechOrderId());
            alert.setOrderedDoctorId(order.getPrescribingDoctorId());
            reportMapper.insertAlert(alert);
            event(report, "ALERT_CREATED", null, PENDING, operator, "教学危急值待开单医生确认");
        }
        return toReportVO(report);
    }

    /** 仅开单医生本人可确认其报告产生的异常；必须填写教学处置说明。 */
    @Transactional
    public ReportAlertVO acknowledgeAlert(Long alertId, AcknowledgeReportAlertCommand command) {
        AuthPrincipal operator = requireDoctor();
        TechReportAlert alert = reportMapper.selectAlertByIdForUpdate(alertId);
        if (alert == null || !operator.getId().equals(alert.getOrderedDoctorId())) {
            throw BusinessException.forbidden("report.alert.notFound");
        }
        if (!PENDING.equals(alert.getStatus())) {
            throw BusinessException.conflict("report.alert.alreadyAcknowledged");
        }
        String disposition = command == null ? null : required(command.disposition(), "report.alert.dispositionRequired", 500);
        LocalDateTime now = LocalDateTime.now();
        if (reportMapper.acknowledgeAlert(alertId, operator.getId(), disposition, now) != 1) {
            throw BusinessException.conflict("report.stateChanged");
        }
        alert.setStatus("ACKNOWLEDGED");
        alert.setDisposition(disposition);
        alert.setAcknowledgedBy(operator.getId());
        alert.setAcknowledgedAt(now);
        TechReport report = reportMapper.selectById(alert.getReportId());
        event(report, "ALERT_ACKNOWLEDGE", PENDING, "ACKNOWLEDGED", operator, disposition);
        return toAlertVO(alert);
    }

    @Transactional(readOnly = true)
    public List<ReportAlertVO> listAlerts(String status) {
        AuthPrincipal operator = requireDoctor();
        String normalized = status == null || status.isBlank() ? null : status.trim().toUpperCase(Locale.ROOT);
        if (normalized != null && !PENDING.equals(normalized) && !"ACKNOWLEDGED".equals(normalized)) {
            throw BusinessException.badRequest("report.alert.statusInvalid");
        }
        return reportMapper.listAlertsByDoctor(operator.getId(), normalized).stream().map(this::toAlertVO).toList();
    }

    @Transactional(readOnly = true)
    public List<ReportEventVO> listEvents(Long id) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechReport report = reportMapper.selectById(id);
        if (report == null) {
            throw BusinessException.forbidden("report.notFound");
        }
        TechOrder order = requireOrder(report.getTechOrderId());
        boolean allowed = (operator.getRoleCode() == RoleCode.OUTPATIENT_DOCTOR && operator.getId().equals(order.getPrescribingDoctorId()))
                || (isAuthorRole(operator.getRoleCode()) && operator.getDepartmentId() != null
                && operator.getDepartmentId().equals(order.getExecutingDepartmentId())
                && TechOrderType.valueOf(operator.getRoleCode() == RoleCode.CHECK_DOCTOR ? "CHECK" : operator.getRoleCode() == RoleCode.LAB_DOCTOR ? "LAB" : "TREATMENT") == order.getTechType());
        if (!allowed) {
            throw BusinessException.forbidden("report.scope.forbidden");
        }
        return reportMapper.listEvents(id).stream().map(e -> new ReportEventVO(e.getId(), e.getAction(), e.getFromStatus(),
                e.getToStatus(), e.getOperatorRole(), e.getNote(), DateFormats.format(e.getCreatedAt()))).toList();
    }

    private void event(TechReport report, String action, Object from, Object to, AuthPrincipal operator, String note) {
        TechReportEvent event = new TechReportEvent();
        event.setReportId(report.getId());
        event.setTechOrderId(report.getTechOrderId());
        event.setAction(action);
        event.setFromStatus(from == null ? null : from.toString());
        event.setToStatus(to == null ? null : to.toString());
        event.setOperatorId(operator.getId());
        event.setOperatorRole(operator.getRoleCode().name());
        event.setNote(note);
        reportMapper.insertEvent(event);
    }

    private TechReport lockReport(Long id) {
        TechReport report = id == null ? null : reportMapper.selectByIdForUpdate(id);
        if (report == null) {
            throw BusinessException.forbidden("report.notFound");
        }
        return report;
    }

    private TechOrder requireOrder(Long orderId) {
        TechOrder order = techOrderMapper.selectById(orderId);
        if (order == null) {
            throw BusinessException.forbidden("report.order.notFound");
        }
        return order;
    }

    private AuthPrincipal requireDoctor() {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (operator.getRoleCode() != RoleCode.OUTPATIENT_DOCTOR) {
            throw BusinessException.forbidden("report.doctorOnly");
        }
        return operator;
    }

    private boolean isAuthorRole(RoleCode role) {
        return role == RoleCode.CHECK_DOCTOR || role == RoleCode.LAB_DOCTOR || role == RoleCode.TREATMENT_DOCTOR;
    }

    private TechOrderType requireAuthorType(AuthPrincipal operator) {
        RoleCode role = operator.getRoleCode();
        if (!isAuthorRole(role)) {
            throw BusinessException.forbidden("report.authorOnly");
        }
        return role == RoleCode.CHECK_DOCTOR ? TechOrderType.CHECK : role == RoleCode.LAB_DOCTOR ? TechOrderType.LAB : TechOrderType.TREATMENT;
    }

    private void requireAuthorScope(AuthPrincipal operator, TechOrder order) {
        TechOrderType type = requireAuthorType(operator);
        if (type != order.getTechType() || operator.getDepartmentId() == null
                || !operator.getDepartmentId().equals(order.getExecutingDepartmentId())) {
            throw BusinessException.forbidden("report.scope.forbidden");
        }
        if (order.getStatus() != TechOrderStatus.COMPLETED) {
            throw BusinessException.badRequest("report.order.notCompleted");
        }
    }

    private String required(String value, String key, int max) {
        String normalized = value == null ? null : value.trim();
        if (normalized == null || normalized.isEmpty() || normalized.length() > max) {
            throw BusinessException.badRequest(key);
        }
        return normalized;
    }

    private String optional(String value, int max, String tooLongKey) {
        String normalized = value == null ? null : value.trim();
        if (normalized == null || normalized.isEmpty()) return null;
        if (normalized.length() > max) throw BusinessException.badRequest(tooLongKey);
        return normalized;
    }

    private List<ReportRowCommand> normalizeRows(List<ReportRowCommand> raw) {
        if (raw == null || raw.isEmpty() || raw.size() > MAX_ROWS) {
            throw BusinessException.badRequest("report.rows.invalid");
        }
        List<ReportRowCommand> normalized = new ArrayList<>();
        for (ReportRowCommand row : raw) {
            if (row == null) throw BusinessException.badRequest("report.rows.invalid");
            String flag = row.abnormalFlag() == null ? "" : row.abnormalFlag().trim().toUpperCase(Locale.ROOT);
            try {
                ReportAbnormalFlag.valueOf(flag);
            } catch (IllegalArgumentException e) {
                throw BusinessException.badRequest("report.rows.invalid");
            }
            normalized.add(new ReportRowCommand(
                    required(row.itemName(), "report.rows.invalid", 120),
                    required(row.resultText(), "report.rows.invalid", 500),
                    optional(row.unit(), 40, "report.rows.invalid"),
                    optional(row.referenceRange(), 120, "report.rows.invalid"), flag));
        }
        return normalized;
    }

    private String jsonRows(List<ReportRowCommand> rows) {
        try {
            return objectMapper.writeValueAsString(rows);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot serialize structured report rows", e);
        }
    }

    private List<ReportRowCommand> readRows(TechReport report) {
        try {
            List<ReportRowCommand> rows = objectMapper.readValue(report.getStructuredJson(), new TypeReference<List<ReportRowCommand>>() {});
            return rows == null ? List.of() : rows;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read structured report rows", e);
        }
    }

    private boolean isCritical(TechReport report) {
        return readRows(report).stream().anyMatch(r -> ReportAbnormalFlag.CRITICAL.name().equals(r.abnormalFlag()));
    }

    private TechReportVO toReportVO(TechReport r) {
        List<ReportRowVO> rows = readRows(r).stream().map(x -> new ReportRowVO(x.itemName(), x.resultText(), x.unit(), x.referenceRange(), x.abnormalFlag())).toList();
        return new TechReportVO(r.getId(), r.getTechOrderId(), r.getVersionNo(), r.getStatus().name(), r.getReportTitle(),
                r.getFindings(), r.getConclusion(), rows, rows.stream().anyMatch(x -> "CRITICAL".equals(x.abnormalFlag())),
                r.getCreatedBy(), DateFormats.format(r.getCreatedAt()), DateFormats.format(r.getUpdatedAt()),
                r.getSubmittedBy(), DateFormats.format(r.getSubmittedAt()), r.getReviewedBy(), DateFormats.format(r.getReviewedAt()),
                r.getReviewComment(), r.getPublishedBy(), DateFormats.format(r.getPublishedAt()));
    }

    private ReportAlertVO toAlertVO(TechReportAlert a) {
        TechReport report = reportMapper.selectById(a.getReportId());
        TechOrderVO order = techOrderMapper.findVoById(a.getTechOrderId());
        return new ReportAlertVO(a.getId(), a.getReportId(), report == null ? null : report.getVersionNo(),
                report == null ? null : report.getReportTitle(), a.getTechOrderId(), order == null ? null : order.getOrderNo(),
                order == null ? null : order.getRegistrationId(), order == null ? null : order.getPatientName(),
                order == null ? null : order.getTechType(), a.getStatus(), a.getDisposition(),
                DateFormats.format(a.getCreatedAt()), DateFormats.format(a.getAcknowledgedAt()));
    }
}
