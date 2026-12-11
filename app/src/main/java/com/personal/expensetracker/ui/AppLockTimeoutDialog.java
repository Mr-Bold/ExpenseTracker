package com.personal.expensetracker.ui;

import android.app.Activity;

import androidx.appcompat.app.AlertDialog;

import com.personal.expensetracker.R;
import com.personal.expensetracker.security.AppLockManager;

public final class AppLockTimeoutDialog {
    private AppLockTimeoutDialog() {
    }

    public static void show(Activity activity, Runnable onChanged) {
        AppLockManager lockManager = AppLockManager.getInstance(activity);
        new AlertDialog.Builder(activity)
                .setTitle(R.string.accounts_lock_timeout)
                .setSingleChoiceItems(
                        R.array.lock_timeout_options,
                        lockManager.getTimeoutIndex(),
                        (dialog, selectedIndex) -> {
                            lockManager.setTimeoutIndex(selectedIndex);
                            onChanged.run();
                            dialog.dismiss();
                        })
                .setNegativeButton(R.string.account_cancel, null)
                .show();
    }
}
