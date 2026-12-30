package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.Schedule;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.ScheduleMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.NoGenerator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * P1-B教学候选：取号/签到事实、同日冲突确认、爽约信誉、替诊告知。
 * 规则数值来自 p1b_policy 表，是明确标注的教学默认值，不是P-08/P-09/P-13已确认的正式参数。
 * 每次变更同时写事实表、审计日志；短信仍是站内模拟。
 */
@Service
public class P1bAppService {
    private final JdbcTemplate jdbc;
    private final RegistrationMapper registrationMapper;
    private final ScheduleMapper scheduleMapper;
    private final BusinessLogService logService;
    private final SimulatedNotificationService notificationService;
    private final NoGenerator noGenerator;

    public P1bAppService(JdbcTemplate jdbc, RegistrationMapper registrationMapper, ScheduleMapper scheduleMapper,
                         BusinessLogService logService, SimulatedNotificationService notificationService,
                         NoGenerator noGenerator) {
        this.jdbc = jdbc;
        this.registrationMapper = registrationMapper;
        this.scheduleMapper = scheduleMapper;
        this.logService = logService;
        this.notificationService = notificationService;
        this.noGenerator = noGenerator;
    }

    public record PolicyVO(int initialScore, int noShowDeduction, int restrictThreshold, int restrictionDays,
                           int recoveryBonus, String duplicateScope, String duplicateMode, String note) {}
    public record AttendanceVO(Long registrationId, String actionType, String channel, String operatorType,
                               Long operatorId, String occurredAt) {}
    public record CreditLedgerVO(Long id, Long registrationId, String registrationNo, String eventType, int delta,
                                 int scoreAfter, String note, String occurredAt) {}
    public record CreditVO(Long patientId, String patientName, int score, int initialScore, int restrictThreshold,
                           boolean restricted, String restrictedUntil, int noShowCount, int recoveryCount,
                           List<CreditLedgerVO> ledger) {}
    public record DuplicateWarningVO(Long registrationId, String registrationNo, String patientName,
                                     String departmentNameZh, String doctorNameZh, String workDate, String period,
                                     String status) {}
    public record DuplicateCheckVO(Long patientId, Long scheduleId, List<DuplicateWarningVO> warnings,
                                   boolean requiresConfirmation) {}
    public record DoctorLevelVO(Long staffId, String nameZh, String levelCode, int levelRank, String levelLabel) {}
    public record ReplacementVO(Long id, String offerNo, Long registrationId, String registrationNo, Long patientId,
                                String patientName, String originalDoctorName, String originalDoctorLevel,
                                String proposedDoctorName, String proposedDoctorLevel, String proposedDepartmentName,
                                String proposedWorkDate, String proposedPeriod, int proposedRemainingSlots,
                                BigDecimal originalFee, String reason, String status, String followUpStatus,
                                String followUpNote, String createdAt, String respondedAt, String followUpAt) {}
    public record EligibleReplacementVO(Long scheduleId, String workDate, String period, int remainingSlots,
                                        BigDecimal registrationFee, DoctorLevelVO doctor, String departmentNameZh) {}
    public record AttendanceCommand(String actionType) {}
    public record ReplacementCreateCommand(Long registrationId, Long proposedScheduleId, String reason) {}
    public record ReplacementRespondCommand(Boolean accept) {}
    public record FollowUpCommand(String note) {}

    // ---------------------------------------------------------- policy & attendance

    public PolicyVO policy() {
        return jdbc.queryForObject("SELECT initial_score, no_show_deduction, restrict_threshold, restriction_days, recovery_bonus, duplicate_scope, duplicate_mode, note FROM p1b_policy WHERE id=1",
                (rs, n) -> new PolicyVO(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5),
                        rs.getString(6), rs.getString(7), rs.getString(8)));
    }

    private static String dt(Timestamp value) { return value == null ? null : DateFormats.format(value.toLocalDateTime()); }
    private static String fmt(LocalDateTime value) { return value == null ? null : DateFormats.format(value); }

    public List<AttendanceVO> listAttendance(Long registrationId) {
        return jdbc.query("SELECT registration_id, action_type, channel, operator_type, operator_id, occurred_at FROM attendance_record WHERE registration_id=? ORDER BY id",
                (rs, n) -> new AttendanceVO(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        (Long) rs.getObject(5), dt(rs.getTimestamp(6))), registrationId);
    }

    public boolean isNoShow(Long registrationId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM no_show_record WHERE registration_id=?", Integer.class, registrationId);
        return count != null && count > 0;
    }

    public boolean hasReplacement(Long registrationId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM replacement_offer WHERE registration_id=?", Integer.class, registrationId);
        return count != null && count > 0;
    }

    @Transactional
    public AttendanceVO recordStaffAttendance(Long registrationId, String actionType) {
        AuthPrincipal operator = AuthContext.requireStaff();
        return recordAttendance(registrationId, actionType, false, OperatorType.STAFF, operator.getId(), operator.getDisplayName());
    }

    @Transactional
    public AttendanceVO recordPublicAttendance(Long registrationId, String actionType) {
        AuthPrincipal operator = AuthContext.requirePublic();
        return recordAttendance(registrationId, actionType, true, OperatorType.PATIENT, operator.getId(), operator.getDisplayName());
    }

    private AttendanceVO recordAttendance(Long registrationId, String actionType, boolean publicChannel,
                                          OperatorType operatorType, Long operatorId, String operatorName) {
        String action = actionType == null ? "" : actionType.trim().toUpperCase();
        if (!"PICKUP".equals(action) && !"CHECKIN".equals(action)) {
            throw BusinessException.badRequest("p1b.attendance.actionInvalid");
        }
        Registration r = registrationMapper.selectByIdForUpdate(registrationId);
        if (r == null) throw BusinessException.badRequest("registration.notFound");
        if (publicChannel) requireOwnedPatient(r.getPatientId());
        LocalDateTime now = LocalDateTime.now();
        if (r.getStatus() != RegistrationStatus.WAIT_CONSULTATION) {
            throw BusinessException.badRequest("p1b.attendance.statusInvalid", r.getStatus());
        }
        // 由MySQL直接比较DATE与CURDATE，避免JVM/JDBC时区把DATE转换偏移而误拒。
        Integer onAppointmentDate = jdbc.queryForObject("SELECT COUNT(*) FROM schedule WHERE id=? AND work_date=CURDATE()", Integer.class, r.getScheduleId());
        if (onAppointmentDate == null || onAppointmentDate == 0) {
            throw BusinessException.badRequest("p1b.attendance.notToday");
        }
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM attendance_record WHERE registration_id=? AND action_type=?", Integer.class, registrationId, action);
        if (exists != null && exists > 0) throw BusinessException.conflict("p1b.attendance.alreadyRecorded", action);
        String channel = publicChannel ? "PUBLIC_SELF_SERVICE" : "WINDOW";
        jdbc.update("INSERT INTO attendance_record(registration_id,action_type,channel,operator_type,operator_id,occurred_at) VALUES(?,?,?,?,?,?)",
                registrationId, action, channel, operatorType.name(), operatorId, now);
        logService.log(BusinessObjectType.ATTENDANCE, registrationId, action, null, r.getStatus().name(),
                operatorType, operatorId, operatorName, r.getPatientId(), registrationId, null, null,
                "channel=" + channel + ", teaching attendance fact; pickup and check-in are separate");
        List<AttendanceVO> rows = listAttendance(registrationId);
        return rows.get(rows.size() - 1);
    }

    // ---------------------------------------------------------- credit

    // 定时触发已拆到独立Bean P1bScheduledJobs，经Spring代理调用本Bean的@Transactional方法，禁止在此自调用定时入口。

    private void requireOwnedPatient(Long patientId) {
        AuthPrincipal p = AuthContext.requirePublic();
        Integer owned = jdbc.queryForObject("SELECT COUNT(*) FROM patient WHERE id=? AND patient_account_id=?", Integer.class, patientId, p.getId());
        if (owned == null || owned == 0) throw BusinessException.forbidden("p1b.patient.notOwned");
    }

    private void ensureCredit(Long patientId) {
        PolicyVO policy = policy();
        jdbc.update("INSERT IGNORE INTO patient_credit(patient_id,score) SELECT id, ? FROM patient WHERE id=?", policy.initialScore(), patientId);
        jdbc.update("INSERT IGNORE INTO patient_credit(patient_id,score) VALUES(?,?)", patientId, policy.initialScore());
    }

    public CreditVO creditDetail(Long patientId) {
        ensureCredit(patientId);
        PolicyVO policy = policy();
        CreditVO summary = jdbc.queryForObject("SELECT c.patient_id, p.name, c.score, c.restricted_until FROM patient_credit c JOIN patient p ON p.id=c.patient_id WHERE c.patient_id=?",
                (rs, n) -> {
                    LocalDateTime until = rs.getTimestamp(4) == null ? null : rs.getTimestamp(4).toLocalDateTime();
                    int score = rs.getInt(3);
                    boolean restricted = score < policy.restrictThreshold() && until != null && until.isAfter(LocalDateTime.now());
                    return new CreditVO(rs.getLong(1), rs.getString(2), score, policy.initialScore(), policy.restrictThreshold(), restricted, fmt(until), 0, 0, List.of());
                }, patientId);
        if (summary == null) throw BusinessException.badRequest("patient.notFound");
        int noShow = jdbc.queryForObject("SELECT COUNT(*) FROM no_show_record WHERE patient_id=?", Integer.class, patientId);
        int recovery = jdbc.queryForObject("SELECT COUNT(*) FROM credit_ledger WHERE patient_id=? AND event_type='VISIT_RECOVERY'", Integer.class, patientId);
        List<CreditLedgerVO> ledger = jdbc.query("SELECT l.id,l.registration_id,r.registration_no,l.event_type,l.delta,l.score_after,l.note,l.occurred_at FROM credit_ledger l LEFT JOIN registration r ON r.id=l.registration_id WHERE l.patient_id=? ORDER BY l.id DESC",
                (rs, n) -> new CreditLedgerVO(rs.getLong(1), (Long) rs.getObject(2), rs.getString(3), rs.getString(4), rs.getInt(5), rs.getInt(6), rs.getString(7), dt(rs.getTimestamp(8))), patientId);
        return new CreditVO(summary.patientId(), summary.patientName(), summary.score(), summary.initialScore(), summary.restrictThreshold(), summary.restricted(), summary.restrictedUntil(), noShow, recovery, ledger);
    }

    /** 当前公众账号名下实际就诊人的信誉摘要；结算由于系统在查询前执行，保证隔日自动认定。 */
    @Transactional
    public List<CreditVO> myCredits() {
        AuthPrincipal account = AuthContext.requirePublic();
        settleDueNoShows();
        List<Long> ids = jdbc.queryForList("SELECT id FROM patient WHERE patient_account_id=? ORDER BY id", Long.class, account.getId());
        return ids.stream().map(this::creditDetail).toList();
    }

    @Transactional
    public CreditVO staffCredit(Long patientId) {
        settleDueNoShows();
        return creditDetail(patientId);
    }

    /**
     * 对已过预约日、仍为RESERVED/WAIT_CONSULTATION且未同时完成取号+签到的有效预约记爽约。
     * 已退号、已接诊/完成、有非患者替诊记录、两项均完成均豁免；每张挂号单只认定一次。
     */
    @Transactional
    public synchronized int settleDueNoShows() {
        PolicyVO policy = policy();
        LocalDateTime now = LocalDateTime.now();
        List<Long> due = jdbc.query("SELECT r.id FROM registration r JOIN schedule s ON s.id=r.schedule_id WHERE s.work_date < CURDATE() AND r.status IN ('RESERVED','WAIT_CONSULTATION') AND NOT EXISTS (SELECT 1 FROM no_show_record n WHERE n.registration_id=r.id) AND NOT EXISTS (SELECT 1 FROM replacement_offer o WHERE o.registration_id=r.id) AND (SELECT COUNT(*) FROM attendance_record a WHERE a.registration_id=r.id) < 2 ORDER BY r.id FOR UPDATE",
                (rs, n) -> rs.getLong(1));
        int settled = 0;
        for (Long regId : due) {
            Long patientId = jdbc.queryForObject("SELECT patient_id FROM registration WHERE id=?", Long.class, regId);
            ensureCredit(patientId);
            int score = jdbc.queryForObject("SELECT score FROM patient_credit WHERE patient_id=?", Integer.class, patientId);
            int deducted = Math.min(score, policy.noShowDeduction());
            int after = score - deducted;
            LocalDateTime until = after < policy.restrictThreshold() ? now.plusDays(policy.restrictionDays()) : null;
            jdbc.update("UPDATE patient_credit SET score=?, restricted_until=? WHERE patient_id=?", after, until, patientId);
            jdbc.update("INSERT INTO no_show_record(registration_id,patient_id,deducted,score_after,settled_at) VALUES(?,?,?,?,?)", regId, patientId, deducted, after, now);
            if (deducted > 0) {
                jdbc.update("INSERT INTO credit_ledger(patient_id,registration_id,event_type,delta,score_after,note,occurred_at) VALUES(?,?,?,?,?,?,?)",
                        patientId, regId, "NO_SHOW_DEDUCTION", -deducted, after,
                        "预约日已结束且未同时完成取号+签到；教学策略每次-" + policy.noShowDeduction() + (until == null ? "" : "；限制线上预约至" + fmt(until)), now);
            }
            logService.log(BusinessObjectType.PATIENT_CREDIT, patientId, "NO_SHOW_DEDUCTION", null, after < policy.restrictThreshold() ? "RESTRICTED" : "NORMAL",
                    OperatorType.SYSTEM, null, "P1B_NO_SHOW_SETTLER", patientId, regId, null,
                    "due appointment missed pickup/check-in; policy deduction=" + policy.noShowDeduction(), "score " + score + " -> " + after + (until == null ? "" : ", restrictedUntil=" + fmt(until)));
            settled++;
        }
        return settled;
    }

    /** 完成一次真实就诊后恢复少量信誉；每条挂号单最多一次；教学演示规则。 */
    @Transactional
    public void rewardCompletedVisit(Long registrationId) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM credit_ledger WHERE registration_id=? AND event_type='VISIT_RECOVERY'", Integer.class, registrationId);
        if (exists != null && exists > 0) return;
        Registration r = registrationMapper.selectById(registrationId);
        if (r == null || r.getStatus() != RegistrationStatus.COMPLETED) return;
        PolicyVO policy = policy();
        Long patientId = r.getPatientId();
        ensureCredit(patientId);
        int score = jdbc.queryForObject("SELECT score FROM patient_credit WHERE patient_id=?", Integer.class, patientId);
        int bonus = Math.min(policy.recoveryBonus(), 100 - score);
        if (bonus <= 0) return;
        int after = score + bonus;
        LocalDateTime now = LocalDateTime.now();
        if (after >= policy.restrictThreshold()) {
            jdbc.update("UPDATE patient_credit SET score=?, restricted_until=NULL WHERE patient_id=?", after, patientId);
        } else {
            jdbc.update("UPDATE patient_credit SET score=? WHERE patient_id=?", after, patientId);
        }
        jdbc.update("INSERT INTO credit_ledger(patient_id,registration_id,event_type,delta,score_after,note,occurred_at) VALUES(?,?,?,?,?,?,?)",
                patientId, registrationId, "VISIT_RECOVERY", bonus, after, "完成一次就诊，教学演示恢复+" + policy.recoveryBonus(), now);
        logService.log(BusinessObjectType.PATIENT_CREDIT, patientId, "VISIT_RECOVERY", String.valueOf(score), String.valueOf(after),
                OperatorType.SYSTEM, null, "P1B_CREDIT_RECOVERY", patientId, registrationId, null,
                "completed visit recovery; policy +" + policy.recoveryBonus(), "score " + score + " -> " + after);
    }

    // ---------------------------------------------------------- duplicate same-day warning

    public DuplicateCheckVO checkDuplicate(Long patientId, Long scheduleId) {
        if (patientId == null || scheduleId == null) throw BusinessException.badRequest("generic.badRequest");
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) throw BusinessException.badRequest("schedule.notFound");
        List<DuplicateWarningVO> warnings = jdbc.query("SELECT r.id,r.registration_no,p.name,d.name_zh,doc.name_zh,s.work_date,s.period,r.status FROM registration r JOIN patient p ON p.id=r.patient_id JOIN schedule s ON s.id=r.schedule_id JOIN department d ON d.id=r.department_id JOIN staff_account doc ON doc.id=r.doctor_id WHERE r.patient_id=? AND s.work_date=? AND r.status <> 'CANCELLED' ORDER BY s.period,r.id",
                (rs, n) -> new DuplicateWarningVO(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getDate(6).toLocalDate().toString(), rs.getString(7), rs.getString(8)), patientId, schedule.getWorkDate());
        return new DuplicateCheckVO(patientId, scheduleId, warnings, !warnings.isEmpty());
    }

    public DuplicateCheckVO publicDuplicate(Long patientId, Long scheduleId) {
        requireOwnedPatient(patientId);
        return checkDuplicate(patientId, scheduleId);
    }

    /** 预约/窗口挂号统一守卫：按实际就诊人同日有效挂号提示，用户确认后才允许继续。 */
    public void assertBookingAllowed(Long patientId, Long scheduleId, boolean confirmedDuplicate, boolean publicChannel) {
        PolicyVO policy = policy();
        if (publicChannel) {
            settleDueNoShows();
            CreditVO c = creditDetail(patientId);
            if (c.restricted()) {
                throw BusinessException.forbidden("p1b.credit.restricted", c.score(), c.restrictThreshold(), c.restrictedUntil());
            }
        }
        DuplicateCheckVO check = checkDuplicate(patientId, scheduleId);
        if ("WARN_CONFIRM".equals(policy.duplicateMode()) && !check.warnings().isEmpty() && !confirmedDuplicate) {
            throw BusinessException.conflict("p1b.duplicate.confirmRequired");
        }
    }

    // ---------------------------------------------------------- replacement offers

    public List<DoctorLevelVO> doctorLevels() {
        return jdbc.query("SELECT a.id,a.name_zh,p.level_code,p.level_rank FROM staff_account a JOIN doctor_profile p ON p.staff_id=a.id ORDER BY p.level_rank DESC,a.id",
                (rs, n) -> levelVO(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4)));
    }

    private static DoctorLevelVO levelVO(Long id, String name, String code, int rank) {
        String label = rank >= 4 ? "主任医师" : rank >= 3 ? "副主任医师" : "主治医师";
        return new DoctorLevelVO(id, name, code, rank, label);
    }

    private DoctorLevelVO doctorLevel(Long doctorId) {
        return jdbc.queryForObject("SELECT a.id,a.name_zh,p.level_code,p.level_rank FROM staff_account a JOIN doctor_profile p ON p.staff_id=a.id WHERE a.id=?",
                (rs, n) -> levelVO(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4)), doctorId);
    }

    public List<ReplacementVO> listReplacements(boolean publicOnly) {
        Long accountId = null;
        if (publicOnly) accountId = AuthContext.requirePublic().getId();
        String sql = "SELECT o.id,o.offer_no,o.registration_id,r.registration_no,o.patient_id,p.name,od.name_zh,o.original_doctor_level,pd.name_zh,o.proposed_doctor_level,dd.name_zh,s.work_date,s.period,s.remaining_slots,o.original_fee,o.reason,o.status,o.follow_up_status,o.follow_up_note,o.created_at,o.responded_at,o.follow_up_at FROM replacement_offer o JOIN registration r ON r.id=o.registration_id JOIN patient p ON p.id=o.patient_id JOIN staff_account od ON od.id=o.original_doctor_id JOIN staff_account pd ON pd.id=o.proposed_doctor_id JOIN schedule s ON s.id=o.proposed_schedule_id JOIN department dd ON dd.id=s.department_id " +
                (publicOnly ? "WHERE p.patient_account_id=? " : "") + "ORDER BY o.id DESC";
        Object[] args = publicOnly ? new Object[]{accountId} : new Object[]{};
        return jdbc.query(sql, (rs, n) -> new ReplacementVO(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4), rs.getLong(5), rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9), rs.getString(10), rs.getString(11), rs.getDate(12).toLocalDate().toString(), rs.getString(13), rs.getInt(14), rs.getBigDecimal(15), rs.getString(16), rs.getString(17), rs.getString(18), rs.getString(19), dt(rs.getTimestamp(20)), dt(rs.getTimestamp(21)), dt(rs.getTimestamp(22))), args);
    }

    public List<EligibleReplacementVO> eligibleSchedules(Long registrationId) {
        Registration r = registrationMapper.selectById(registrationId);
        if (r == null) throw BusinessException.badRequest("registration.notFound");
        DoctorLevelVO original = doctorLevel(r.getDoctorId());
        Long hospitalId = firstLong(jdbc.query("SELECT real_hospital_id FROM department WHERE id=?",
                (rs, n) -> (Long) rs.getObject(1), r.getDepartmentId()));
        if (hospitalId == null) return List.of();
        // 仅同医院、启用科室、启用医生、严格更高等级且有未来余号的排班可作替诊候选。
        return jdbc.query("SELECT s.id,s.work_date,s.period,s.remaining_slots,s.registration_fee,a.id,a.name_zh,dp.level_code,dp.level_rank,d.name_zh FROM schedule s JOIN staff_account a ON a.id=s.doctor_id JOIN doctor_profile dp ON dp.staff_id=a.id JOIN department d ON d.id=s.department_id WHERE s.enabled=1 AND a.enabled=1 AND a.role_id=3 AND d.enabled=1 AND d.real_hospital_id=? AND s.remaining_slots>0 AND s.work_date>=CURDATE() AND dp.level_rank>? AND s.doctor_id<>? ORDER BY s.work_date,s.period,s.id",
                (rs, n) -> new EligibleReplacementVO(rs.getLong(1), rs.getDate(2).toLocalDate().toString(), rs.getString(3), rs.getInt(4), rs.getBigDecimal(5), levelVO(rs.getLong(6), rs.getString(7), rs.getString(8), rs.getInt(9)), rs.getString(10)), hospitalId, original.levelRank(), r.getDoctorId());
    }

    private static Long firstLong(List<Long> values) {
        return values == null || values.isEmpty() ? null : values.get(0);
    }

    @Transactional
    public ReplacementVO createReplacement(ReplacementCreateCommand cmd) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (cmd == null || cmd.registrationId() == null || cmd.proposedScheduleId() == null || cmd.reason() == null || cmd.reason().isBlank()) {
            throw BusinessException.badRequest("p1b.replacement.required");
        }
        String reason = cmd.reason().trim();
        if (reason.length() > 280) throw BusinessException.badRequest("p1b.replacement.reasonTooLong");
        Registration r = registrationMapper.selectByIdForUpdate(cmd.registrationId());
        if (r == null) throw BusinessException.badRequest("registration.notFound");
        if (r.getStatus() != RegistrationStatus.RESERVED && r.getStatus() != RegistrationStatus.WAIT_CONSULTATION && r.getStatus() != RegistrationStatus.WAIT_PAY) {
            throw BusinessException.badRequest("p1b.replacement.statusInvalid", r.getStatus());
        }
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM replacement_offer WHERE registration_id=?", Integer.class, r.getId());
        if (existing != null && existing > 0) throw BusinessException.conflict("p1b.replacement.exists");
        Schedule proposed = scheduleMapper.selectByIdForUpdate(cmd.proposedScheduleId());
        if (proposed == null || !Boolean.TRUE.equals(proposed.getEnabled()) || proposed.getRemainingSlots() == null || proposed.getRemainingSlots() <= 0
                || proposed.getWorkDate().isBefore(LocalDate.now())) throw BusinessException.badRequest("p1b.replacement.scheduleUnavailable");
        DoctorLevelVO original = doctorLevel(r.getDoctorId());
        DoctorLevelVO target = doctorLevel(proposed.getDoctorId());
        if (target.levelRank() <= original.levelRank()) throw BusinessException.badRequest("p1b.replacement.notHigherLevel");
        Long originalHospitalId = firstLong(jdbc.query("SELECT real_hospital_id FROM department WHERE id=?",
                (rs, n) -> (Long) rs.getObject(1), r.getDepartmentId()));
        Long proposedHospitalId = firstLong(jdbc.query("SELECT d.real_hospital_id FROM schedule s JOIN department d ON d.id=s.department_id JOIN staff_account a ON a.id=s.doctor_id WHERE s.id=? AND d.enabled=1 AND a.enabled=1 AND a.role_id=3",
                (rs, n) -> (Long) rs.getObject(1), proposed.getId()));
        if (originalHospitalId == null || proposedHospitalId == null || !originalHospitalId.equals(proposedHospitalId)) {
            throw BusinessException.badRequest("p1b.replacement.crossHospital");
        }
        LocalDateTime now = LocalDateTime.now();
        String no = noGenerator.nextReplacementOfferNo();
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO replacement_offer(offer_no,registration_id,patient_id,original_schedule_id,original_doctor_id,original_doctor_level,original_doctor_rank,proposed_schedule_id,proposed_doctor_id,proposed_doctor_level,proposed_doctor_rank,original_fee,reason,status,created_by,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,'PENDING_PATIENT',?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, no); ps.setLong(2, r.getId()); ps.setLong(3, r.getPatientId()); ps.setLong(4, r.getScheduleId()); ps.setLong(5, r.getDoctorId()); ps.setString(6, original.levelCode()); ps.setInt(7, original.levelRank()); ps.setLong(8, proposed.getId()); ps.setLong(9, proposed.getDoctorId()); ps.setString(10, target.levelCode()); ps.setInt(11, target.levelRank()); ps.setBigDecimal(12, r.getRegistrationFee()); ps.setString(13, reason); ps.setLong(14, operator.getId()); ps.setObject(15, now);
            return ps;
        }, key);
        Number id = key.getKey();
        notificationService.replacementOffered(r, no, reason, original.levelLabel(), target.levelLabel(), proposed.getDoctorNameZh(), proposed.getWorkDate(), proposed.getPeriod(), fmt(now));
        logService.log(BusinessObjectType.REPLACEMENT_OFFER, id == null ? null : id.longValue(), "CREATE", null, "PENDING_PATIENT", OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), r.getPatientId(), r.getId(), r.getRegistrationFee(), reason,
                "originalDoctor=" + original.nameZh() + "/" + original.levelLabel() + ", proposedDoctor=" + target.nameZh() + "/" + target.levelLabel() + ", originalFee=" + r.getRegistrationFee());
        return listReplacements(false).stream().filter(o -> no.equals(o.offerNo())).findFirst().orElseThrow();
    }

    @Transactional
    public ReplacementVO respondReplacement(Long offerId, Boolean accept) {
        AuthPrincipal account = AuthContext.requirePublic();
        if (accept == null) throw BusinessException.badRequest("generic.badRequest");
        // 验收加固：同一告知单的接受/拒绝必须串行。先校验本人归属，再锁定告知单行，避免并发重复接受两次占号。
        List<Long> owners = jdbc.query("SELECT p.patient_account_id FROM replacement_offer o JOIN patient p ON p.id=o.patient_id WHERE o.id=?", (rs, n) -> (Long) rs.getObject(1), offerId);
        if (owners.isEmpty()) throw BusinessException.badRequest("p1b.replacement.notFound");
        if (!account.getId().equals(owners.get(0))) throw BusinessException.forbidden("p1b.replacement.notOwned");
        String lockedStatus = jdbc.queryForObject("SELECT status FROM replacement_offer WHERE id=? FOR UPDATE", String.class, offerId);
        if (!"PENDING_PATIENT".equals(lockedStatus)) throw BusinessException.badRequest("p1b.replacement.alreadyResponded");
        ReplacementVO offer = listReplacements(true).stream().filter(o -> o.id().equals(offerId)).findFirst()
                .orElseThrow(() -> BusinessException.forbidden("p1b.replacement.notOwned"));
        LocalDateTime now = LocalDateTime.now();
        if (accept) {
            Registration r = registrationMapper.selectByIdForUpdate(offer.registrationId());
            // 验收加固：患者选择期间原挂号可能已退号、接诊或完成；先核验状态/原预约日/替诊日，禁止复活失效挂号或白占替诊号源。
            Long originalScheduleId = jdbc.queryForObject("SELECT original_schedule_id FROM replacement_offer WHERE id=?", Long.class, offerId);
            Long proposedScheduleId = jdbc.queryForObject("SELECT proposed_schedule_id FROM replacement_offer WHERE id=?", Long.class, offerId);
            Integer originalDateOver = jdbc.queryForObject("SELECT COUNT(*) FROM schedule WHERE id=? AND work_date < CURDATE()", Integer.class, originalScheduleId);
            Integer proposedDateOver = jdbc.queryForObject("SELECT COUNT(*) FROM schedule WHERE id=? AND work_date < CURDATE()", Integer.class, proposedScheduleId);
            boolean statusStillValid = r != null && (r.getStatus() == RegistrationStatus.RESERVED || r.getStatus() == RegistrationStatus.WAIT_CONSULTATION || r.getStatus() == RegistrationStatus.WAIT_PAY);
            boolean originalExpired = originalDateOver != null && originalDateOver > 0;
            boolean proposedExpired = proposedDateOver != null && proposedDateOver > 0;
            if (!statusStillValid || originalExpired || proposedExpired) {
                String currentStatus = r == null ? "MISSING" : String.valueOf(r.getStatus());
                String note = originalExpired
                        ? "原预约日期已过，替诊告知自动失效，不占号源"
                        : proposedExpired
                        ? "替诊日期已过，替诊告知自动失效，不占号源"
                        : "原挂号单状态已变为" + currentStatus + "（已退号/已接诊/已完成等），替诊告知自动失效，不占号源，请另行咨询窗口";
                jdbc.update("UPDATE replacement_offer SET status='INVALIDATED',follow_up_status='CLOSED',follow_up_note=?,follow_up_at=?,responded_at=? WHERE id=? AND status='PENDING_PATIENT'", note, now, now, offerId);
                logService.log(BusinessObjectType.REPLACEMENT_OFFER, offerId, "INVALIDATE_STALE", "PENDING_PATIENT", "INVALIDATED", OperatorType.PATIENT,
                        account.getId(), account.getDisplayName(), offer.patientId(), offer.registrationId(), offer.originalFee(), offer.reason(),
                        "reject stale acceptance; registrationStatus=" + currentStatus + ", originalScheduleId=" + originalScheduleId
                                + ", proposedScheduleId=" + proposedScheduleId + ", originalExpired=" + originalExpired + ", proposedExpired=" + proposedExpired + "; no slot consumed");
                return listReplacements(true).stream().filter(o -> o.id().equals(offerId)).findFirst().orElseThrow();
            }
            Schedule scheduled = scheduleMapper.selectByIdForUpdate(proposedScheduleId);
            if (scheduled == null || !Boolean.TRUE.equals(scheduled.getEnabled())) throw BusinessException.badRequest("p1b.replacement.scheduleUnavailable");
            if (scheduleMapper.decrementSlot(scheduled.getId()) != 1) throw BusinessException.badRequest("p1b.replacement.scheduleUnavailable");
            Integer maxQueue = registrationMapper.selectMaxQueueNo(scheduled.getId());
            String queueNo = String.format("%03d", (maxQueue == null ? 0 : maxQueue) + 1);
            // 保留原挂号单、原挂号费与状态；只更换实际就诊医生/排班/排队号。原排班名额作为停诊占用不释放。
            jdbc.update("UPDATE registration SET schedule_id=?,doctor_id=?,department_id=?,queue_no=?,updated_at=? WHERE id=?",
                    scheduled.getId(), scheduled.getDoctorId(), scheduled.getDepartmentId(), queueNo, now, r.getId());
            int changed = jdbc.update("UPDATE replacement_offer SET status='ACCEPTED',follow_up_status='NONE',responded_at=? WHERE id=? AND status='PENDING_PATIENT'", now, offerId);
            if (changed != 1) throw BusinessException.badRequest("p1b.replacement.alreadyResponded");
            logService.log(BusinessObjectType.REPLACEMENT_OFFER, offerId, "ACCEPT", "PENDING_PATIENT", "ACCEPTED", OperatorType.PATIENT,
                    account.getId(), account.getDisplayName(), offer.patientId(), r.getId(), offer.originalFee(), offer.reason(),
                    "accepted replacement: doctorId=" + scheduled.getDoctorId() + ", scheduleId=" + scheduled.getId() + ", originalFee preserved");
        } else {
            int changed = jdbc.update("UPDATE replacement_offer SET status='REJECTED',follow_up_status='OPEN',responded_at=? WHERE id=? AND status='PENDING_PATIENT'", now, offerId);
            if (changed != 1) throw BusinessException.badRequest("p1b.replacement.alreadyResponded");
            logService.log(BusinessObjectType.REPLACEMENT_OFFER, offerId, "REJECT", "PENDING_PATIENT", "REJECTED", OperatorType.PATIENT,
                    account.getId(), account.getDisplayName(), offer.patientId(), offer.registrationId(), offer.originalFee(), offer.reason(),
                    "patient declined; manual follow-up required, not counted as no-show");
        }
        return listReplacements(true).stream().filter(o -> o.id().equals(offerId)).findFirst().orElseThrow();
    }

    @Transactional
    public ReplacementVO followUpReplacement(Long offerId, FollowUpCommand cmd) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (cmd == null || cmd.note() == null || cmd.note().isBlank()) throw BusinessException.badRequest("p1b.replacement.followUpRequired");
        String note = cmd.note().trim();
        if (note.length() > 450) throw BusinessException.badRequest("p1b.replacement.noteTooLong");
        // 人工跟进也锁告知单，避免两名工作人员并发重复登记关闭同一待办。
        List<String> locked = jdbc.query("SELECT status FROM replacement_offer WHERE id=? FOR UPDATE", (rs, n) -> rs.getString(1), offerId);
        if (locked.isEmpty()) throw BusinessException.badRequest("p1b.replacement.notFound");
        List<ReplacementVO> all = listReplacements(false);
        ReplacementVO offer = all.stream().filter(o -> o.id().equals(offerId)).findFirst().orElseThrow(() -> BusinessException.badRequest("p1b.replacement.notFound"));
        if (!"REJECTED".equals(offer.status()) || !"OPEN".equals(offer.followUpStatus())) throw BusinessException.badRequest("p1b.replacement.followUpNotOpen");
        LocalDateTime now = LocalDateTime.now();
        int changed = jdbc.update("UPDATE replacement_offer SET status='MANUAL_CLOSED',follow_up_status='CLOSED',follow_up_note=?,follow_up_at=? WHERE id=? AND status='REJECTED' AND follow_up_status='OPEN'", note, now, offerId);
        if (changed != 1) throw BusinessException.badRequest("p1b.replacement.followUpNotOpen");
        logService.log(BusinessObjectType.REPLACEMENT_OFFER, offerId, "MANUAL_FOLLOW_UP", "REJECTED", "MANUAL_CLOSED", OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), offer.patientId(), offer.registrationId(), offer.originalFee(), offer.reason(), note);
        return listReplacements(false).stream().filter(o -> o.id().equals(offerId)).findFirst().orElseThrow();
    }
}
