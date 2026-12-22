package com.minecopilot.util;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Formatacao de datas e duracoes para UI e relatorios. */
public final class TimeFormat {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private TimeFormat() {}

    public static String date(Instant instant) {
        return instant == null ? "" : DATE.format(instant);
    }

    public static Instant startOfDay(Instant instant) {
        return instant.truncatedTo(ChronoUnit.DAYS);
    }

    public static String relative(Instant then, Instant now) {
        if (then == null) return "";
        Duration d = Duration.between(then, now);
        if (d.isNegative()) d = d.negated();
        long minutes = d.toMinutes();
        if (minutes < 1) return "agora";
        if (minutes < 60) return minutes + " min";
        long hours = d.toHours();
        if (hours < 24) return hours + " h";
        return d.toDays() + " d";
    }
}
