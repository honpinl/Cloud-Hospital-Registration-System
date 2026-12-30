package com.neusoft.his.support;

import java.util.List;

/**
 * P2 FR-23 教学模拟优待类型目录。
 * 条件只是供患者自述的演示文案：不查询证件/政府接口，不作真实法定资格判断，也不决定价格。
 */
public final class PriorityPolicyCatalog {
    public record Policy(String code, String nameZh, String nameEn, String conditionZh, String conditionEn) {}

    public static final String APPROVAL_MODE = "TEACHING_IMMEDIATE_AUTO";

    private static final List<Policy> ALL = List.of(
            new Policy("CHILD_CARE", "儿童关爱优待（教学模拟）", "Child care priority (teaching demo)",
                    "该实际就诊人未满14周岁（由账号持有人代为声明，无需上传证件）。",
                    "The patient is under 14 (declared by the account holder; no documents required)."),
            new Policy("SENIOR_CARE", "老年关爱优待（教学模拟）", "Senior care priority (teaching demo)",
                    "该实际就诊人年满60周岁（仅作本人声明，无需上传证件）。",
                    "The patient is aged 60 or above (self-declared only; no documents required)."),
            new Policy("MATERNITY_CARE", "孕产关爱优待（教学模拟）", "Maternity care priority (teaching demo)",
                    "该实际就诊人处于孕期、产期或哺乳期（仅作本人声明，不记录医学证明）。",
                    "The patient is pregnant, postpartum or breastfeeding (self-declared only; no medical proof recorded)."),
            new Policy("HONOR_CARE", "荣誉关爱优待（教学模拟）", "Honour care priority (teaching demo)",
                    "该实际就诊人属于退役军人、现役军人或其他荣誉贡献人员（仅作本人声明）。",
                    "The patient is a veteran, serving military member or another honourable contributor (self-declared only).")
    );

    private PriorityPolicyCatalog() {
    }

    public static List<Policy> all() {
        return ALL;
    }

    public static Policy find(String code) {
        if (code == null) return null;
        return ALL.stream().filter(p -> p.code().equals(code)).findFirst().orElse(null);
    }
}
