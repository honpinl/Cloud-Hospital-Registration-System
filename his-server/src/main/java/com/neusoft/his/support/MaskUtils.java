package com.neusoft.his.support;

/** 敏感信息展示脱敏（NFR-03）。 */
public final class MaskUtils {

    private MaskUtils() {
    }

    public static String maskDocumentNo(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        int len = value.length();
        if (len <= 4) {
            return "*".repeat(len);
        }
        if (len <= 8) {
            return value.substring(0, 1) + "****" + value.substring(len - 2);
        }
        return value.substring(0, 3) + "***********" + value.substring(len - 4);
    }

    public static String maskPhone(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        int len = value.length();
        if (len <= 4) {
            return "*".repeat(len);
        }
        if (len <= 7) {
            return value.substring(0, 2) + "***" + value.substring(len - 2);
        }
        return value.substring(0, 3) + "****" + value.substring(len - 4);
    }

    public static String maskEmail(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        int at = value.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = value.substring(0, at);
        String domain = value.substring(at);
        if (local.length() <= 2) {
            return local.substring(0, 1) + "***" + domain;
        }
        return local.substring(0, 2) + "***" + domain;
    }
}
