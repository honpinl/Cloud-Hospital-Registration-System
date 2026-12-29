package com.neusoft.his.app;

import com.neusoft.his.support.DateFormats;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ROOT 运营数据看板：只做聚合只读查询，不修改任何业务数据。
 * 所有指标直接来自当前数据库真实业务表，供管理端图表展示。
 */
@Service
public class DashboardAppService {

    private final JdbcTemplate jdbc;

    public DashboardAppService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record KpiVO(
            long totalRegistrations,
            long todayRegistrations,
            long activeRegistrations,
            long cancelledRegistrations,
            long totalPatients,
            long totalStaff,
            BigDecimal totalPaidAmount,
            BigDecimal totalRefundedAmount,
            long pendingSettlementCount,
            long pendingTechOrders,
            long totalDrugKinds,
            long lowStockDrugCount,
            long noShowCount,
            long restrictedPatientCount,
            long pendingReplacementCount,
            long openFollowUpReplacementCount,
            long upcomingTotalSlots,
            long upcomingRemainingSlots
    ) {
    }

    public record DailyPointVO(String date, long count) {
    }

    public record ScheduleSupplyVO(String date, long totalSlots, long remainingSlots, long usedSlots) {
    }

    public record DepartmentSupplyVO(String departmentName, long totalSlots, long remainingSlots, long usedSlots) {
    }

    public record PaymentMethodStatVO(String method, long count, BigDecimal amount) {
    }

    public record RegistrationStatusStatVO(String status, long count) {
    }

    public record DrugStockVO(String drugCode, String nameZh, String unit, int stockQuantity, boolean enabled, boolean lowStock) {
    }

    public record OverviewVO(
            String generatedAt,
            KpiVO kpi,
            List<DailyPointVO> dailyRegistrations,
            List<ScheduleSupplyVO> scheduleSupply,
            List<DepartmentSupplyVO> departmentSupplyTop,
            List<PaymentMethodStatVO> paymentDistribution,
            List<RegistrationStatusStatVO> registrationStatusDistribution,
            List<DrugStockVO> drugStocks
    ) {
    }

    @Transactional(readOnly = true)
    public OverviewVO overview() {
        Date sqlToday = jdbc.queryForObject("SELECT CURDATE()", Date.class);
        LocalDate today = sqlToday == null ? LocalDate.now() : sqlToday.toLocalDate();
        Timestamp todayStart = Timestamp.valueOf(today.atStartOfDay());
        Timestamp tomorrowStart = Timestamp.valueOf(today.plusDays(1).atStartOfDay());

        long totalRegistrations = count("SELECT COUNT(*) FROM registration");
        long todayRegistrations = count("SELECT COUNT(*) FROM registration WHERE created_at >= ? AND created_at < ?", todayStart, tomorrowStart);
        long activeRegistrations = count("SELECT COUNT(*) FROM registration WHERE status IN ('WAIT_PAY','RESERVED','WAIT_CONSULTATION','IN_CONSULTATION')");
        long cancelledRegistrations = count("SELECT COUNT(*) FROM registration WHERE status = 'CANCELLED'");
        long totalPatients = count("SELECT COUNT(*) FROM patient");
        long totalStaff = count("SELECT COUNT(*) FROM staff_account WHERE enabled = 1");
        long pendingSettlementCount = count("SELECT COUNT(*) FROM settlement WHERE status = 'WAIT_PAY'");
        long pendingTechOrders = count("SELECT COUNT(*) FROM tech_order WHERE status = 'WAIT_EXECUTE'");
        long totalDrugKinds = count("SELECT COUNT(*) FROM drug");
        long lowStockDrugCount = count("SELECT COUNT(*) FROM drug WHERE enabled = 1 AND stock_quantity <= 2");
        long noShowCount = count("SELECT COUNT(*) FROM no_show_record");
        long restrictedPatientCount = count(
                "SELECT COUNT(*) FROM patient_credit c JOIN p1b_policy p ON p.id = 1 " +
                "WHERE c.score < p.restrict_threshold AND c.restricted_until IS NOT NULL AND c.restricted_until > NOW()");
        long pendingReplacementCount = count("SELECT COUNT(*) FROM replacement_offer WHERE status = 'PENDING_PATIENT'");
        long openFollowUpReplacementCount = count("SELECT COUNT(*) FROM replacement_offer WHERE status = 'REJECTED' AND follow_up_status = 'OPEN'");

        BigDecimal totalPaidAmount = jdbc.queryForObject(
                "SELECT COALESCE(SUM(paid_amount), 0) FROM settlement WHERE status IN ('PAID','REFUNDED')", BigDecimal.class);
        BigDecimal totalRefundedAmount = jdbc.queryForObject(
                "SELECT COALESCE(SUM(refunded_amount), 0) FROM settlement", BigDecimal.class);
        if (totalPaidAmount == null) totalPaidAmount = BigDecimal.ZERO;
        if (totalRefundedAmount == null) totalRefundedAmount = BigDecimal.ZERO;

        // 近 7 天挂号趋势（含今天；无挂号日期补 0）
        Map<String, Long> regByDate = new HashMap<>();
        jdbc.query(
                "SELECT DATE_FORMAT(created_at, '%Y-%m-%d') d, COUNT(*) c FROM registration " +
                "WHERE created_at >= ? AND created_at < ? GROUP BY d",
                rs -> { regByDate.put(rs.getString("d"), rs.getLong("c")); },
                Timestamp.valueOf(today.minusDays(6).atStartOfDay()), tomorrowStart);
        List<DailyPointVO> dailyRegistrations = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String d = today.minusDays(i).toString();
            dailyRegistrations.add(new DailyPointVO(d, regByDate.getOrDefault(d, 0L)));
        }

        // 未来 7 天号源供给（含今天；无排班日期补 0）
        Map<String, long[]> supplyByDate = new HashMap<>();
        jdbc.query(
                "SELECT DATE_FORMAT(work_date, '%Y-%m-%d') d, COALESCE(SUM(total_slots), 0) total, COALESCE(SUM(remaining_slots), 0) remain " +
                "FROM schedule WHERE enabled = 1 AND work_date BETWEEN ? AND ? GROUP BY d",
                rs -> { supplyByDate.put(rs.getString("d"), new long[]{rs.getLong("total"), rs.getLong("remain")}); },
                Date.valueOf(today), Date.valueOf(today.plusDays(6)));
        List<ScheduleSupplyVO> scheduleSupply = new ArrayList<>();
        long upcomingTotalSlots = 0L;
        long upcomingRemainingSlots = 0L;
        for (int i = 0; i < 7; i++) {
            String d = today.plusDays(i).toString();
            long[] pair = supplyByDate.getOrDefault(d, new long[]{0L, 0L});
            long total = pair[0];
            long remaining = Math.max(0L, pair[1]);
            long used = Math.max(0L, total - remaining);
            scheduleSupply.add(new ScheduleSupplyVO(d, total, remaining, used));
            upcomingTotalSlots += total;
            upcomingRemainingSlots += remaining;
        }

        // 科室号源供给 Top 8（今天及未来启用排班）
        List<DepartmentSupplyVO> departmentSupplyTop = jdbc.query(
                "SELECT d.name_zh, COALESCE(SUM(s.total_slots), 0) total, COALESCE(SUM(s.remaining_slots), 0) remaining " +
                "FROM schedule s JOIN department d ON d.id = s.department_id " +
                "WHERE s.enabled = 1 AND s.work_date >= ? GROUP BY d.id, d.name_zh " +
                "HAVING SUM(s.total_slots) > 0 ORDER BY SUM(s.total_slots) DESC, d.name_zh LIMIT 8",
                (rs, rowNum) -> {
                    long total = rs.getLong("total");
                    long remaining = Math.max(0L, rs.getLong("remaining"));
                    return new DepartmentSupplyVO(rs.getString("name_zh"), total, remaining, Math.max(0L, total - remaining));
                }, Date.valueOf(today));

        // 支付方式金额占比
        List<PaymentMethodStatVO> paymentDistribution = jdbc.query(
                "SELECT payment_method, COUNT(*) c, COALESCE(SUM(paid_amount), 0) amount FROM settlement " +
                "WHERE status IN ('PAID','REFUNDED') AND payment_method IS NOT NULL " +
                "GROUP BY payment_method ORDER BY amount DESC, payment_method",
                (rs, rowNum) -> new PaymentMethodStatVO(rs.getString("payment_method"), rs.getLong("c"), rs.getBigDecimal("amount")));

        // 挂号状态分布
        List<RegistrationStatusStatVO> registrationStatusDistribution = jdbc.query(
                "SELECT status, COUNT(*) c FROM registration GROUP BY status ORDER BY c DESC, status",
                (rs, rowNum) -> new RegistrationStatusStatVO(rs.getString("status"), rs.getLong("c")));

        // 药品库存快照（按库存升序，优先展示低库存）
        List<DrugStockVO> drugStocks = jdbc.query(
                "SELECT drug_code, name_zh, unit, stock_quantity, enabled FROM drug ORDER BY stock_quantity ASC, id ASC LIMIT 10",
                (rs, rowNum) -> {
                    int stock = rs.getInt("stock_quantity");
                    boolean enabled = rs.getBoolean("enabled");
                    return new DrugStockVO(rs.getString("drug_code"), rs.getString("name_zh"), rs.getString("unit"),
                            stock, enabled, enabled && stock <= 2);
                });

        KpiVO kpi = new KpiVO(
                totalRegistrations, todayRegistrations, activeRegistrations, cancelledRegistrations,
                totalPatients, totalStaff, totalPaidAmount, totalRefundedAmount,
                pendingSettlementCount, pendingTechOrders, totalDrugKinds, lowStockDrugCount,
                noShowCount, restrictedPatientCount, pendingReplacementCount, openFollowUpReplacementCount,
                upcomingTotalSlots, upcomingRemainingSlots);

        return new OverviewVO(
                DateFormats.format(LocalDateTime.now()),
                kpi,
                dailyRegistrations,
                scheduleSupply,
                departmentSupplyTop,
                paymentDistribution,
                registrationStatusDistribution,
                drugStocks);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }
}
