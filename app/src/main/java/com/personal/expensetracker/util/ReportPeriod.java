package com.personal.expensetracker.util;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public final class ReportPeriod {
    private ReportPeriod() {
    }

    public static Range currentWeek(long timestamp, Locale locale, TimeZone timeZone) {
        WeekPeriod week = WeekPeriod.containing(timestamp, locale, timeZone);
        return new Range(week.getStartMillis(), week.getEndMillis());
    }

    public static Range currentMonth(long timestamp, Locale locale, TimeZone timeZone) {
        Calendar start = startOfDay(timestamp, locale, timeZone);
        start.set(Calendar.DAY_OF_MONTH, 1);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.MONTH, 1);
        return new Range(start.getTimeInMillis(), end.getTimeInMillis());
    }

    public static Range currentYear(long timestamp, Locale locale, TimeZone timeZone) {
        Calendar start = startOfDay(timestamp, locale, timeZone);
        start.set(Calendar.MONTH, Calendar.JANUARY);
        start.set(Calendar.DAY_OF_MONTH, 1);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.YEAR, 1);
        return new Range(start.getTimeInMillis(), end.getTimeInMillis());
    }

    public static Range inclusiveDates(
            int startYear,
            int startMonth,
            int startDay,
            int endYear,
            int endMonth,
            int endDay,
            Locale locale,
            TimeZone timeZone) {
        Calendar start = calendarDate(startYear, startMonth, startDay, locale, timeZone);
        Calendar end = calendarDate(endYear, endMonth, endDay, locale, timeZone);
        if (end.before(start)) {
            throw new IllegalArgumentException("The end date must not be before the start date.");
        }
        end.add(Calendar.DAY_OF_YEAR, 1);
        return new Range(start.getTimeInMillis(), end.getTimeInMillis());
    }

    private static Calendar startOfDay(long timestamp, Locale locale, TimeZone timeZone) {
        Calendar calendar = Calendar.getInstance(timeZone, locale);
        calendar.setTimeInMillis(timestamp);
        setStartOfDay(calendar);
        return calendar;
    }

    private static Calendar calendarDate(
            int year,
            int month,
            int day,
            Locale locale,
            TimeZone timeZone) {
        Calendar calendar = Calendar.getInstance(timeZone, locale);
        calendar.clear();
        calendar.set(year, month, day, 0, 0, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar;
    }

    private static void setStartOfDay(Calendar calendar) {
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
    }

    public static final class Range {
        public final long startMillis;
        public final long endMillis;

        private Range(long startMillis, long endMillis) {
            this.startMillis = startMillis;
            this.endMillis = endMillis;
        }
    }
}
