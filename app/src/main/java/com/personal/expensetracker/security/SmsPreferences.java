package com.personal.expensetracker.security;

import android.content.Context;

public final class SmsPreferences {
    private static final String PREFERENCES_NAME = "sms_recognition";
    private static final String ENABLED_KEY = "enabled";

    private SmsPreferences() {
    }

    public static boolean isEnabled(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getBoolean(ENABLED_KEY, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(ENABLED_KEY, enabled)
                .apply();
    }

    public static void reset(Context context) {
        context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply();
    }
}
