package com.personal.expensetracker.security;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

public final class AppPreferences {
    private static final String PREFERENCES_NAME = "app_preferences";
    private static final String HIDE_DASHBOARD_BALANCES_KEY = "hide_dashboard_balances";
    private static final String THEME_MODE_KEY = "theme_mode";

    private AppPreferences() {
    }

    public static boolean areDashboardBalancesHidden(Context context) {
        return preferences(context).getBoolean(HIDE_DASHBOARD_BALANCES_KEY, false);
    }

    public static void setDashboardBalancesHidden(Context context, boolean hidden) {
        preferences(context).edit().putBoolean(HIDE_DASHBOARD_BALANCES_KEY, hidden).apply();
    }

    public static int getThemeMode(Context context) {
        int mode = preferences(context).getInt(
                THEME_MODE_KEY,
                AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        return isSupportedThemeMode(mode)
                ? mode
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    }

    public static void setThemeMode(Context context, int mode) {
        if (!isSupportedThemeMode(mode)) {
            throw new IllegalArgumentException("Unsupported theme mode.");
        }
        preferences(context).edit().putInt(THEME_MODE_KEY, mode).apply();
    }

    public static void reset(Context context) {
        preferences(context).edit().clear().apply();
    }

    private static boolean isSupportedThemeMode(int mode) {
        return mode == AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                || mode == AppCompatDelegate.MODE_NIGHT_NO
                || mode == AppCompatDelegate.MODE_NIGHT_YES;
    }

    private static android.content.SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }
}
