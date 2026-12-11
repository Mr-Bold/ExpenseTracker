package com.personal.expensetracker;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.personal.expensetracker.security.AppLockManager;
import com.personal.expensetracker.security.AppPreferences;

public final class ExpenseTrackerApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppPreferences.getThemeMode(this));
        AppLockManager.getInstance(this).registerActivityCallbacks(this);
    }
}
