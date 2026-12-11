package com.personal.expensetracker;

import com.personal.expensetracker.util.WeekPeriod;

import org.junit.Test;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class WeekPeriodTest {
    @Test
    public void usesLocaleFirstDayAndExclusiveSevenDayEnd() {
        Calendar input = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        input.set(2026, Calendar.JANUARY, 7, 15, 30, 0);
        input.set(Calendar.MILLISECOND, 0);

        WeekPeriod usWeek = WeekPeriod.containing(
                input.getTimeInMillis(),
                Locale.US,
                TimeZone.getTimeZone("UTC"));
        WeekPeriod ukWeek = WeekPeriod.containing(
                input.getTimeInMillis(),
                Locale.UK,
                TimeZone.getTimeZone("UTC"));

        Calendar usStart = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        usStart.setTimeInMillis(usWeek.getStartMillis());
        Calendar ukStart = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.UK);
        ukStart.setTimeInMillis(ukWeek.getStartMillis());

        assertEquals(Calendar.SUNDAY, usStart.get(Calendar.DAY_OF_WEEK));
        assertEquals(Calendar.MONDAY, ukStart.get(Calendar.DAY_OF_WEEK));
        assertEquals(7L * 24L * 60L * 60L * 1000L,
                usWeek.getEndMillis() - usWeek.getStartMillis());
    }
}
