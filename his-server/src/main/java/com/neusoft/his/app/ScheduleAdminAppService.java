package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.domain.Department;
import com.neusoft.his.domain.Schedule;
import com.neusoft.his.domain.StaffAccount;
import com.neusoft.his.mapper.DepartmentMapper;
import com.neusoft.his.mapper.ScheduleMapper;
import com.neusoft.his.mapper.StaffAccountMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.ScheduleVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * P1-C 排班运营教学候选：仅由控制器的 ROOT 权限开放。
 * 首增量只做开诊排班、调整总号源、停诊/复诊；不改历史挂号、价格快照、医生资料或已有收费。
 */
@Service
public class ScheduleAdminAppService {
    private static final int MAX_SLOTS = 200;
    private static final BigDecimal MAX_FEE = new BigDecimal("99999999.99");
    private final ScheduleMapper scheduleMapper;
    private final StaffAccountMapper staffMapper;
    private final DepartmentMapper departmentMapper;
    private final BusinessLogService logService;

    public ScheduleAdminAppService(ScheduleMapper scheduleMapper, StaffAccountMapper staffMapper,
                                   DepartmentMapper departmentMapper, BusinessLogService logService) {
        this.scheduleMapper = scheduleMapper;
        this.staffMapper = staffMapper;
        this.departmentMapper = departmentMapper;
        this.logService = logService;
    }

    public List<ScheduleVO> listForAdmin(String from, String to, Long departmentId, Long doctorId, String status) {
        LocalDate fromDate = parseDate(from);
        LocalDate toDate = parseDate(to);
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw BusinessException.badRequest("schedule.admin.dateRangeInvalid");
        }
        Boolean enabled = null;
        if (status != null && !status.isBlank()) {
            enabled = switch (status.trim().toUpperCase()) {
                case "ALL" -> null;
                case "ENABLED" -> Boolean.TRUE;
                case "DISABLED" -> Boolean.FALSE;
                default -> throw BusinessException.badRequest("schedule.admin.statusInvalid");
            };
        }
        return scheduleMapper.listAllForAdmin(fromDate, toDate, departmentId, doctorId, enabled)
                .stream().map(ScheduleAppService::toVO).toList();
    }

    @Transactional
    public ScheduleVO create(ScheduleAdminCommand command, Boolean enabledFlag) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (command == null || command.doctorId() == null || command.departmentId() == null || command.totalSlots() == null) {
            throw BusinessException.badRequest("schedule.admin.required");
        }
        if (Boolean.FALSE.equals(enabledFlag)) throw BusinessException.badRequest("schedule.admin.createActiveOnly");
        LocalDate workDate = parseDate(command.workDate());
        if (workDate == null) throw BusinessException.badRequest("schedule.admin.dateRequired");
        if (workDate.isBefore(LocalDate.now())) throw BusinessException.badRequest("schedule.admin.pastReadOnly");
        String period = normalizePeriod(command.period());
        int total = validateTotal(command.totalSlots());
        BigDecimal fee = validateFee(command.registrationFee());
        StaffAccount doctor = staffMapper.selectById(command.doctorId());
        if (doctor == null || !Boolean.TRUE.equals(doctor.getEnabled())
                || !RoleCode.OUTPATIENT_DOCTOR.name().equals(doctor.getRoleCode())) {
            throw BusinessException.badRequest("schedule.admin.doctorInvalid");
        }
        Department department = departmentMapper.selectById(command.departmentId());
        if (department == null || !Boolean.TRUE.equals(department.getEnabled())) {
            throw BusinessException.badRequest("schedule.admin.departmentInvalid");
        }
        if (doctor.getDepartmentId() == null || !doctor.getDepartmentId().equals(department.getId())) {
            throw BusinessException.badRequest("schedule.admin.doctorDepartmentMismatch");
        }
        if (scheduleMapper.countByDoctorSlot(doctor.getId(), workDate, period) > 0) {
            throw BusinessException.conflict("schedule.admin.slotExists");
        }
        Schedule schedule = new Schedule();
        schedule.setDoctorId(doctor.getId());
        schedule.setDepartmentId(department.getId());
        schedule.setWorkDate(workDate);
        schedule.setPeriod(period);
        schedule.setTotalSlots(total);
        schedule.setRemainingSlots(total);
        schedule.setRegistrationFee(fee);
        schedule.setEnabled(true);
        try {
            scheduleMapper.insert(schedule);
        } catch (DuplicateKeyException duplicate) {
            throw BusinessException.conflict("schedule.admin.slotExists");
        }
        logService.log(BusinessObjectType.SCHEDULE, schedule.getId(), "SCHEDULE_CREATE", null, "ENABLED",
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, fee,
                trimToNull(command.reason()), "doctorId=" + doctor.getId() + ",departmentId=" + department.getId()
                        + ",workDate=" + workDate + ",period=" + period + ",totalSlots=" + total + ",remainingSlots=" + total);
        return ScheduleAppService.toVO(scheduleMapper.selectById(schedule.getId()));
    }

    @Transactional
    public ScheduleVO adjustSlots(Long id, SlotsCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (command == null || command.totalSlots() == null) throw BusinessException.badRequest("schedule.admin.required");
        Schedule current = lockMutable(id);
        int total = validateTotal(command.totalSlots());
        int used = current.getTotalSlots() - current.getRemainingSlots();
        if (total < used) throw BusinessException.conflict("schedule.admin.belowUsed", used);
        if (total == current.getTotalSlots()) throw BusinessException.conflict("schedule.admin.noChange");
        int newRemaining = total - used;
        scheduleMapper.updateSlots(id, total, newRemaining);
        logService.log(BusinessObjectType.SCHEDULE, id, "SCHEDULE_ADJUST_SLOTS",
                String.valueOf(current.getTotalSlots()), String.valueOf(total), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), null, null, current.getRegistrationFee(), trimToNull(command.reason()),
                "used=" + used + ",remainingSlots=" + current.getRemainingSlots() + "->" + newRemaining
                        + ",enabled=" + current.getEnabled());
        return ScheduleAppService.toVO(scheduleMapper.selectById(id));
    }

    @Transactional
    public ScheduleVO changeStatus(Long id, StatusCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (command == null || command.enabled() == null) throw BusinessException.badRequest("schedule.admin.required");
        Schedule current = lockMutable(id);
        boolean target = command.enabled();
        if (Boolean.valueOf(target).equals(current.getEnabled())) throw BusinessException.conflict("schedule.admin.noChange");
        if (!target) {
            String reason = trimToNull(command.reason());
            if (reason == null) throw BusinessException.badRequest("schedule.admin.closeReasonRequired");
            if (reason.length() > 200) throw BusinessException.badRequest("schedule.admin.reasonTooLong");
        }
        scheduleMapper.updateEnabled(id, target);
        String action = target ? "SCHEDULE_REOPEN" : "SCHEDULE_CLOSE";
        logService.log(BusinessObjectType.SCHEDULE, id, action, current.getEnabled() ? "ENABLED" : "DISABLED",
                target ? "ENABLED" : "DISABLED", OperatorType.STAFF, operator.getId(), operator.getDisplayName(),
                null, null, current.getRegistrationFee(), trimToNull(command.reason()),
                "affectedReservations=" + (current.getTotalSlots() - current.getRemainingSlots())
                        + ",remainingSlotsPreserved=" + current.getRemainingSlots()
                        + (target ? "" : "; closed only blocks new registrations; existing bookings/settlements unchanged"));
        return ScheduleAppService.toVO(scheduleMapper.selectById(id));
    }

    private Schedule lockMutable(Long id) {
        Schedule current = scheduleMapper.selectByIdForUpdate(id);
        if (current == null) throw BusinessException.badRequest("schedule.admin.notFound");
        if (current.getWorkDate().isBefore(LocalDate.now())) throw BusinessException.conflict("schedule.admin.pastReadOnly");
        return current;
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        LocalDate parsed = DateFormats.parseDateOrNull(value);
        if (parsed == null) throw BusinessException.badRequest("schedule.admin.dateRequired");
        return parsed;
    }

    private static String normalizePeriod(String value) {
        String p = value == null ? "" : value.trim().toUpperCase();
        if (!"AM".equals(p) && !"PM".equals(p)) throw BusinessException.badRequest("schedule.admin.periodInvalid");
        return p;
    }

    private static int validateTotal(Integer value) {
        if (value == null || value < 1 || value > MAX_SLOTS) throw BusinessException.badRequest("schedule.admin.slotsRange");
        return value;
    }

    private static BigDecimal validateFee(BigDecimal value) {
        BigDecimal fee = value == null ? BigDecimal.ZERO : value;
        if (fee.signum() < 0 || fee.scale() > 2 || fee.compareTo(MAX_FEE) > 0) {
            throw BusinessException.badRequest("schedule.admin.feeInvalid");
        }
        return fee.setScale(2);
    }

    private static String trimToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    public record ScheduleAdminCommand(Long doctorId, Long departmentId, String workDate, String period,
                                       Integer totalSlots, BigDecimal registrationFee, String reason) {}
    public record SlotsCommand(Integer totalSlots, String reason) {}
    public record StatusCommand(Boolean enabled, String reason) {}
}
