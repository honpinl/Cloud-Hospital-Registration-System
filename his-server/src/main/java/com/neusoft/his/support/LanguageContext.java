package com.neusoft.his.support;

/** 当前请求语言（zh-CN / en-US），由拦截器根据 Accept-Language 或 X-Language 设置。 */
public final class LanguageContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private LanguageContext() {
    }

    public static void set(String language) {
        CURRENT.set(normalize(language));
    }

    public static String get() {
        String value = CURRENT.get();
        return value == null ? "zh-CN" : value;
    }

    public static boolean isEnglish() {
        return "en-US".equals(get());
    }

    public static String normalize(String language) {
        if (language == null) {
            return "zh-CN";
        }
        String lower = language.trim().toLowerCase();
        return lower.startsWith("en") ? "en-US" : "zh-CN";
    }

    public static void clear() {
        CURRENT.remove();
    }
}
