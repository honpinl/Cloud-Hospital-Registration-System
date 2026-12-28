package com.neusoft.his.support;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class DateFormats {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private DateFormats() {
    }

    public static String format(LocalDateTime value) {
        return value == null ? null : value.format(DATE_TIME);
    }

    public static String format(LocalDate value) {
        return value == null ? null : value.format(DATE);
    }

    public static LocalDate parseDateOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static String nowText(LocalDateTime value) {
        return format(value);
    }
}
