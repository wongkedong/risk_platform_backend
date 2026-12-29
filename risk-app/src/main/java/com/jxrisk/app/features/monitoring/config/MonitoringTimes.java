package com.jxrisk.app.features.monitoring.config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Lenient date/time parser for monitoring configuration requests. Accepts ISO local date,
 * ISO local date-time, {@code yyyy-MM-dd HH:mm:ss} and offset date-time values.
 */
final class MonitoringTimes {

    private static final DateTimeFormatter SPACE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private MonitoringTimes() {
    }

    static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
            // try next format
        }
        try {
            return LocalDateTime.parse(text, SPACE_FORMATTER);
        } catch (DateTimeParseException ignored) {
            // try next format
        }
        try {
            return LocalDate.parse(text).atStartOfDay();
        } catch (DateTimeParseException ignored) {
            // try offset next
        }
        try {
            return OffsetDateTime.parse(text).toLocalDateTime();
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("非法日期格式: " + value);
        }
    }

    static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException ignored) {
            // fall back to date-time parser
        }
        LocalDateTime dateTime = parseDateTime(text);
        return dateTime == null ? null : dateTime.toLocalDate();
    }
}
