package com.gathin.tvhome;

import org.junit.Test;
import java.time.LocalDateTime;
import java.util.Locale;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;

public class ExecutiveCalendarTest {
    private static ExecutiveCalendar at(int year, int month, int day, int hour, int min) {
        return new ExecutiveCalendar(LocalDateTime.of(year, month, day, hour, min),
                Locale.forLanguageTag("es-CO"));
    }

    @Test public void decemberMatchesTheApprovedLayout() {
        ExecutiveCalendar c = at(2026, 12, 21, 20, 40);
        assertEquals("DICIEMBRE 2026", c.month);
        assertEquals("20:40", c.time);
        assertArrayEquals(new String[]{"L","M","X","J","V","S","D"}, c.weekdays);
        assertEquals(0, c.dayAt(0));
        assertEquals(1, c.dayAt(1));
        assertEquals(21, c.highlightedCell());
        assertEquals(21, c.dayAt(c.highlightedCell()));
        assertEquals(31, c.dayAt(31));
        assertEquals(0, c.dayAt(32));
    }

    @Test public void sixRowMonthsAndLeapDaysFit() {
        ExecutiveCalendar may = at(2027, 5, 31, 0, 7);
        assertEquals("00:07", may.time);
        assertEquals(36 - 1, may.highlightedCell());
        assertEquals(31, may.dayAt(35));
        ExecutiveCalendar leap = at(2028, 2, 29, 23, 59);
        assertEquals(29, leap.dayAt(leap.highlightedCell()));
        assertEquals(0, leap.dayAt(leap.highlightedCell() + 1));
        ExecutiveCalendar normal = at(2027, 2, 28, 1, 0);
        assertEquals(28, normal.dayAt(normal.highlightedCell()));
        assertEquals(0, normal.dayAt(normal.highlightedCell() + 1));
    }

    @Test public void updatesExactlyAtMinuteBoundaries() {
        assertEquals(60_000L, ExecutiveCalendar.nextMinuteDelay(120_000L));
        assertEquals(1L, ExecutiveCalendar.nextMinuteDelay(179_999L));
        assertEquals(30_000L, ExecutiveCalendar.nextMinuteDelay(150_000L));
    }
}
