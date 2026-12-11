package com.personal.expensetracker;

import com.personal.expensetracker.util.ReportPeriod;

import org.junit.Test;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class ReportPeriodTest {
    @Test
    public void currentMonthUsesFirstDayAndExclusiveNextMonth() {
        Calendar input = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        input.set(2026, Calendar.MARCH, 19, 13, 30, 0);
        ReportPeriod.Range range = ReportPeriod.currentMonth(
                input.getTimeInMillis(),
                Locale.US,
                TimeZone.getTimeZone("UTC"));

        Calendar start = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        start.setTimeInMillis(range.startMillis);
        Calendar end = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        end.setTimeInMillis(range.endMillis);

        assertEquals(1, start.get(Calendar.DAY_OF_MONTH));
        assertEquals(Calendar.MARCH, start.get(Calendar.MONTH));
        assertEquals(1, end.get(Calendar.DAY_OF_MONTH));
        assertEquals(Calendar.APRIL, end.get(Calendar.MONTH));
    }

    @Test
    public void customRangeIncludesTheSelectedEndDate() {
        ReportPeriod.Range range = ReportPeriod.inclusiveDates(
                2026,
                Calendar.APRIL,
                10,
                2026,
                Calendar.APRIL,
                12,
                Locale.US,
                TimeZone.getTimeZone("UTC"));
        assertEquals(3L * 24L * 60L * 60L * 1000L,
                range.endMillis - range.startMillis);
    }

    @Test(expected = IllegalArgumentException.class)
    public void customRangeRejectsAnEndBeforeTheStart() {
        ReportPeriod.inclusiveDates(
                2026,
                Calendar.APRIL,
                12,
                2026,
                Calendar.APRIL,
                10,
                Locale.US,
                TimeZone.getTimeZone("UTC"));
    }
}
