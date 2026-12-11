package com.personal.expensetracker;

import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.view.WindowManager;
import android.util.Log;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.personal.expensetracker.ui.AccountsActivity;
import com.personal.expensetracker.ui.MoreActivity;
import com.personal.expensetracker.ui.ReportsActivity;
import com.personal.expensetracker.ui.TransactionEditorActivity;
import com.personal.expensetracker.ui.TransactionsActivity;
import com.personal.expensetracker.security.AppLockManager;

import java.util.concurrent.Executor;

public abstract class SecureActivity extends AppCompatActivity {
    private static final String TAG = "SecureActivity";
    private static final int DEVICE_CREDENTIAL_REQUEST = 7101;
    private static final int SECURITY_SETTINGS_REQUEST = 7102;

    private AppLockManager appLockManager;
    private Runnable pendingUnlockAction;
    private boolean authenticationInProgress;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        appLockManager = AppLockManager.getInstance(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    @Override
    protected void onPostCreate(@Nullable Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        applySystemBarStyle();
        setupBottomNavigation();
    }

    private void setupBottomNavigation() {
        View navigation = findViewById(R.id.bottom_navigation);
        if (navigation == null) {
            return;
        }

        setNavigationItem(R.id.nav_home, R.drawable.ic_home_24);
        setNavigationItem(R.id.nav_transactions, R.drawable.ic_receipt_24);
        setNavigationItem(R.id.nav_accounts, R.drawable.ic_wallet_24);
        setNavigationItem(R.id.nav_reports, R.drawable.ic_chart_24);
        setNavigationItem(R.id.nav_more, R.drawable.ic_more_horiz_24);
    }

    private void setNavigationItem(int itemId, int iconResource) {
        View item = findViewById(itemId);
        if (item == null) {
            return;
        }

        boolean selected = itemId == getSelectedNavigationItem();
        item.setSelected(selected);
        ImageView icon = item.findViewById(R.id.bottom_nav_item_icon);
        icon.setImageResource(iconResource);
        icon.setColorFilter(selected ? getColor(R.color.ui_9a6e00) : getColor(R.color.ui_817c72));
        android.widget.TextView title = item.findViewById(R.id.bottom_nav_item_title);
        title.setTextColor(selected ? getColor(R.color.ui_704900) : getColor(R.color.ui_817c72));
        item.setOnClickListener(view -> {
            Class<?> destination = getNavigationDestination(itemId);
            if (destination == null || destination.isInstance(this)) {
                return;
            }

            Intent intent = new Intent(this, destination);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(0, 0);
        });
    }

    private int getSelectedNavigationItem() {
        if (this instanceof MainActivity) {
            return R.id.nav_home;
        }
        if (this instanceof TransactionsActivity || this instanceof TransactionEditorActivity) {
            return R.id.nav_transactions;
        }
        if (this instanceof AccountsActivity) {
            return R.id.nav_accounts;
        }
        if (this instanceof ReportsActivity) {
            return R.id.nav_reports;
        }
        return R.id.nav_more;
    }

    @Nullable
    private Class<?> getNavigationDestination(int itemId) {
        if (itemId == R.id.nav_home) {
            return MainActivity.class;
        }
        if (itemId == R.id.nav_transactions) {
            return TransactionsActivity.class;
        }
        if (itemId == R.id.nav_accounts) {
            return AccountsActivity.class;
        }
        if (itemId == R.id.nav_reports) {
            return ReportsActivity.class;
        }
        if (itemId == R.id.nav_more) {
            return MoreActivity.class;
        }
        return null;
    }

    private void applySystemBarStyle() {
        FrameLayout content = findViewById(android.R.id.content);
        if (content.getChildCount() == 0) {
            return;
        }

        View root = content.getChildAt(0);
        int initialPaddingLeft = root.getPaddingLeft();
        int initialPaddingTop = root.getPaddingTop();
        int initialPaddingRight = root.getPaddingRight();
        int initialPaddingBottom = root.getPaddingBottom();

        View statusBarBackground = new View(this);
        statusBarBackground.setBackgroundColor(Color.rgb(154, 110, 0));
        statusBarBackground.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams statusBarParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                Gravity.TOP);
        content.addView(statusBarBackground, statusBarParams);
        statusBarBackground.bringToFront();

        ViewCompat.setOnApplyWindowInsetsListener(content, (view, windowInsets) -> {
            Insets safeInsets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(
                    initialPaddingLeft + safeInsets.left,
                    initialPaddingTop + safeInsets.top,
                    initialPaddingRight + safeInsets.right,
                    initialPaddingBottom + safeInsets.bottom);
            FrameLayout.LayoutParams params =
                    (FrameLayout.LayoutParams) statusBarBackground.getLayoutParams();
            params.height = safeInsets.top;
            statusBarBackground.setLayoutParams(params);
            return windowInsets;
        });

        WindowInsetsControllerCompat controller =
                new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        controller.show(WindowInsetsCompat.Type.systemBars());
        controller.setAppearanceLightStatusBars(false);
        boolean darkTheme = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        controller.setAppearanceLightNavigationBars(!darkTheme);
        ViewCompat.requestApplyInsets(content);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appLockManager.hasAuthenticated() && appLockManager.shouldAuthenticate()) {
            requestUnlock(() -> {
            });
        }
    }

    protected final void requestUnlock(@NonNull Runnable onUnlocked) {
        if (authenticationInProgress) {
            return;
        }
        if (!appLockManager.shouldAuthenticate()) {
            onUnlocked.run();
            return;
        }

        pendingUnlockAction = onUnlocked;
        authenticationInProgress = true;

        KeyguardManager keyguardManager =
                (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (keyguardManager == null || !keyguardManager.isDeviceSecure()) {
            showSecuritySetupRequired();
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            showBiometricPrompt(true);
            return;
        }

        int biometricStatus = BiometricManager.from(this).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG);
        if (biometricStatus == BiometricManager.BIOMETRIC_SUCCESS) {
            showBiometricPrompt(false);
        } else {
            launchDeviceCredential(keyguardManager);
        }
    }

    private void showBiometricPrompt(boolean allowDeviceCredential) {
        Executor executor = ContextCompat.getMainExecutor(this);
        BiometricPrompt prompt = new BiometricPrompt(
                this,
                executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            @NonNull BiometricPrompt.AuthenticationResult result) {
                        super.onAuthenticationSucceeded(result);
                        completeUnlock();
                    }

                    @Override
                    public void onAuthenticationError(
                            int errorCode,
                            @NonNull CharSequence errString) {
                        super.onAuthenticationError(errorCode, errString);
                        if (!allowDeviceCredential
                                && errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                            KeyguardManager keyguardManager =
                                    (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                            launchDeviceCredential(keyguardManager);
                        } else if (errorCode == BiometricPrompt.ERROR_USER_CANCELED
                                || errorCode == BiometricPrompt.ERROR_CANCELED) {
                            cancelUnlock();
                        } else {
                            KeyguardManager keyguardManager =
                                    (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                            launchDeviceCredential(keyguardManager);
                        }
                    }
                });

        BiometricPrompt.PromptInfo.Builder promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.auth_prompt_title))
                .setSubtitle(getString(R.string.auth_prompt_subtitle));
        if (allowDeviceCredential) {
            promptInfo.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG
                            | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        } else {
            promptInfo.setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    .setNegativeButtonText(getString(R.string.auth_use_device_lock));
        }
        prompt.authenticate(promptInfo.build());
    }

    private void launchDeviceCredential(@Nullable KeyguardManager keyguardManager) {
        if (keyguardManager == null || !keyguardManager.isDeviceSecure()) {
            showSecuritySetupRequired();
            return;
        }

        Intent credentialIntent = keyguardManager.createConfirmDeviceCredentialIntent(
                getString(R.string.auth_prompt_title),
                getString(R.string.auth_prompt_subtitle));
        if (credentialIntent == null) {
            showSecuritySetupRequired();
            return;
        }

        try {
            startActivityForResult(credentialIntent, DEVICE_CREDENTIAL_REQUEST);
        } catch (ActivityNotFoundException exception) {
            Log.e(TAG, "Device credential confirmation is unavailable.", exception);
            showSecuritySetupRequired();
        }
    }

    private void showSecuritySetupRequired() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.auth_setup_required)
                .setPositiveButton(R.string.auth_open_settings, (dialog, which) -> {
                    try {
                        startActivityForResult(
                                new Intent(Settings.ACTION_SECURITY_SETTINGS),
                                SECURITY_SETTINGS_REQUEST);
                    } catch (ActivityNotFoundException exception) {
                        Log.e(TAG, "Security settings are unavailable.", exception);
                        cancelUnlock();
                    }
                })
                .setNegativeButton(R.string.account_cancel, (dialog, which) -> cancelUnlock())
                .setOnCancelListener(dialog -> cancelUnlock())
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == DEVICE_CREDENTIAL_REQUEST) {
            if (resultCode == RESULT_OK) {
                completeUnlock();
            } else {
                cancelUnlock();
            }
        } else if (requestCode == SECURITY_SETTINGS_REQUEST) {
            KeyguardManager keyguardManager =
                    (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            Runnable action = pendingUnlockAction;
            if (keyguardManager != null && keyguardManager.isDeviceSecure() && action != null) {
                authenticationInProgress = false;
                requestUnlock(action);
                return;
            }
            cancelUnlock();
        }
    }

    private void completeUnlock() {
        authenticationInProgress = false;
        appLockManager.markAuthenticated();
        Runnable action = pendingUnlockAction;
        pendingUnlockAction = null;
        if (action != null) {
            action.run();
        }
    }

    private void cancelUnlock() {
        authenticationInProgress = false;
        pendingUnlockAction = null;
        appLockManager.markLocked();
        onAuthenticationCancelled();
    }

    protected void onAuthenticationCancelled() {
        finish();
    }
}
