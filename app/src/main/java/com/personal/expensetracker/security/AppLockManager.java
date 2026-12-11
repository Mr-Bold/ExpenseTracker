package com.personal.expensetracker.security;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

public final class AppLockManager implements Application.ActivityLifecycleCallbacks {
    private static final String PREFERENCES_NAME = "app_lock_settings";
    private static final String TIMEOUT_INDEX_KEY = "timeout_index";
    private static final long[] TIMEOUTS_MS = {0, 30_000, 60_000, 300_000, 600_000};
    private static volatile AppLockManager instance;

    private final SharedPreferences preferences;
    private int startedActivityCount;
    private long backgroundedAtElapsedRealtime;
    private boolean authenticated;

    private AppLockManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    public static AppLockManager getInstance(Context context) {
        AppLockManager current = instance;
        if (current != null) {
            return current;
        }
        synchronized (AppLockManager.class) {
            current = instance;
            if (current == null) {
                current = new AppLockManager(context);
                instance = current;
            }
        }
        return current;
    }

    public void registerActivityCallbacks(Application application) {
        application.registerActivityLifecycleCallbacks(this);
    }

    public synchronized boolean hasAuthenticated() {
        return authenticated;
    }

    public synchronized boolean shouldAuthenticate() {
        if (!authenticated) {
            return true;
        }
        if (backgroundedAtElapsedRealtime == 0) {
            return false;
        }
        long elapsedBackgroundTime =
                SystemClock.elapsedRealtime() - backgroundedAtElapsedRealtime;
        return elapsedBackgroundTime >= getTimeoutMillis();
    }

    public synchronized void markAuthenticated() {
        authenticated = true;
        backgroundedAtElapsedRealtime = 0;
    }

    public synchronized void markLocked() {
        authenticated = false;
        backgroundedAtElapsedRealtime = 0;
    }

    public synchronized void resetToDefaults() {
        preferences.edit().clear().apply();
        markLocked();
    }

    public int getTimeoutIndex() {
        int index = preferences.getInt(TIMEOUT_INDEX_KEY, 2);
        return index >= 0 && index < TIMEOUTS_MS.length ? index : 2;
    }

    public void setTimeoutIndex(int index) {
        if (index < 0 || index >= TIMEOUTS_MS.length) {
            throw new IllegalArgumentException("Invalid inactivity timeout.");
        }
        preferences.edit().putInt(TIMEOUT_INDEX_KEY, index).apply();
    }

    private long getTimeoutMillis() {
        return TIMEOUTS_MS[getTimeoutIndex()];
    }

    @Override
    public synchronized void onActivityStarted(Activity activity) {
        startedActivityCount++;
    }

    @Override
    public synchronized void onActivityStopped(Activity activity) {
        if (startedActivityCount > 0) {
            startedActivityCount--;
        }
        if (startedActivityCount == 0 && !activity.isChangingConfigurations()) {
            backgroundedAtElapsedRealtime = SystemClock.elapsedRealtime();
        }
    }

    @Override
    public void onActivityCreated(Activity activity, android.os.Bundle savedInstanceState) {
    }

    @Override
    public void onActivityResumed(Activity activity) {
    }

    @Override
    public void onActivityPaused(Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, android.os.Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
    }
}
