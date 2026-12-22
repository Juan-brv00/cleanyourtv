package com.gathin.tvhome;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/** Immutable snapshot; the grid starts on Monday and always reserves six rows. */
final class ExecutiveCalendar {
    static final int CELLS = 42;
    private final int offset;
    private final int days;
    final int today;
    final String month;
    final String time;
    final String[] weekdays = new String[7];

    ExecutiveCalendar(LocalDateTime now, Locale locale) {
        YearMonth ym = YearMonth.from(now);
        offset = ym.atDay(1).getDayOfWeek().getValue() - 1;
        days = ym.lengthOfMonth();
        today = now.getDayOfMonth();
        month = now.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).toUpperCase(locale);
        time = now.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT));
        for (int i = 0; i < weekdays.length; i++) {
            weekdays[i] = "es".equals(locale.getLanguage())
                    ? String.valueOf("LMXJVSD".charAt(i))
                    : DayOfWeek.of(i + 1).getDisplayName(TextStyle.NARROW, locale).toUpperCase(locale);
        }
    }

    int dayAt(int cell) {
        int d = cell - offset + 1;
        return cell >= 0 && cell < CELLS && d >= 1 && d <= days ? d : 0;
    }

    int highlightedCell() { return offset + today - 1; }

    /** Delay to the next wall-clock minute, without rendering or polling every second. */
    static long nextMinuteDelay(long wallTimeMillis) {
        return 60_000L - Math.floorMod(wallTimeMillis, 60_000L);
    }
}
