package com.personal.expensetracker.util;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public final class WeekPeriod {
    private final long startMillis;
    private final long endMillis;

    private WeekPeriod(long startMillis, long endMillis) {
        this.startMillis = startMillis;
        this.endMillis = endMillis;
    }

    public static WeekPeriod containing(
            long timestamp,
            Locale locale,
            TimeZone timeZone) {
        Calendar start = Calendar.getInstance(timeZone, locale);
        start.setTimeInMillis(timestamp);
        start.set(Calendar.DAY_OF_WEEK, start.getFirstDayOfWeek());
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_YEAR, 7);
        return new WeekPeriod(start.getTimeInMillis(), end.getTimeInMillis());
    }

    public long getStartMillis() {
        return startMillis;
    }

    public long getEndMillis() {
        return endMillis;
    }
}
