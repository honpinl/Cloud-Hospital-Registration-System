package com.neusoft.his.support;

import java.util.List;
import java.util.Set;

/** 员工端菜单编码白名单（前端按 meta.type 语义映射到路由与页面）。 */
public final class RoleMenus {

    public static final String ADMIN_STAFF = "admin.staff";
    public static final String ADMIN_ROLES = "admin.roles";
    public static final String ADMIN_LOGS = "admin.logs";
    public static final String ADMIN_DASHBOARD = "admin.dashboard";
    public static final String ADMIN_SCHEDULES = "admin.schedules";
    public static final String ADMIN_TECH_ITEMS = "admin.tech-items";
    public static final String CASHIER_SCHEDULES = "cashier.schedules";
    public static final String CASHIER_PATIENTS = "cashier.patients";
    public static final String CASHIER_REGISTRATION = "cashier.registration";
    public static final String CASHIER_SETTLEMENTS = "cashier.settlements";
    public static final String CASHIER_REFUNDS = "cashier.refunds";
    public static final String CASHIER_RECEIPTS = "cashier.receipts";
    public static final String CASHIER_REPLACEMENTS = "cashier.replacements";
    public static final String DOCTOR_WORKBENCH = "doctor.workbench";
    public static final String TECH_WORKBENCH = "tech.workbench";
    public static final String PHARMACY_WORKBENCH = "pharmacy.workbench";
    public static final String PHARMACIST_REVIEW = "pharmacist.review";
    public static final String DOCTOR_SUMMARIES = "doctor.summaries";
    public static final String REPORTS_CENTER = "reports.center";

    public static final List<String> ALL = List.of(
            ADMIN_STAFF, ADMIN_ROLES, ADMIN_LOGS, ADMIN_DASHBOARD, ADMIN_SCHEDULES, ADMIN_TECH_ITEMS,
            CASHIER_SCHEDULES, CASHIER_PATIENTS, CASHIER_REGISTRATION, CASHIER_SETTLEMENTS, CASHIER_REFUNDS, CASHIER_RECEIPTS, CASHIER_REPLACEMENTS,
            DOCTOR_WORKBENCH, DOCTOR_SUMMARIES, TECH_WORKBENCH, PHARMACY_WORKBENCH, PHARMACIST_REVIEW, REPORTS_CENTER);

    public static final Set<String> ALL_SET = Set.copyOf(ALL);

    private RoleMenus() {
    }
}
