package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.button.MaterialButton;
import com.personal.expensetracker.MainActivity;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.ProfileRepository;
import com.personal.expensetracker.data.UserProfileEntity;
import com.personal.expensetracker.security.AppLockManager;
import com.personal.expensetracker.security.AppPreferences;
import com.personal.expensetracker.security.SmsPreferences;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ProfileActivity extends SecureActivity {
    private static final String TAG = "ProfileActivity";
    private static final int MAX_NAME_LENGTH = 80;
    private static final int MAX_PHONE_LENGTH = 32;

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextView nameView;
    private TextView detailNameView;
    private TextView initialsView;
    private TextView phoneView;
    private TextView errorView;
    private MaterialButton editButton;
    private MaterialButton logoutButton;
    private MaterialButton deleteButton;
    private ProfileRepository profileRepository;
    private String currentName;
    private String currentPhone;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        nameView = findViewById(R.id.profile_name);
        detailNameView = findViewById(R.id.profile_detail_name);
        initialsView = findViewById(R.id.profile_initials);
        phoneView = findViewById(R.id.profile_phone);
        errorView = findViewById(R.id.profile_error);
        editButton = findViewById(R.id.profile_edit_button);
        logoutButton = findViewById(R.id.profile_logout_button);
        deleteButton = findViewById(R.id.profile_delete_button);
        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.profile_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        currentName = getString(R.string.login_user_name);
        currentPhone = getString(R.string.login_phone_number);
        renderProfile(null);
        editButton.setEnabled(false);
        deleteButton.setEnabled(false);
        editButton.setOnClickListener(view -> showEditDialog());
        logoutButton.setOnClickListener(view -> showLogoutConfirmation());
        deleteButton.setOnClickListener(view -> showDeleteAccountConfirmation());
        requestUnlock(this::initializeStorage);
    }

    private void initializeStorage() {
        storageExecutor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(getApplicationContext());
                database.getOpenHelper().getWritableDatabase();
                ProfileRepository repository = new ProfileRepository(database);
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    profileRepository = repository;
                    editButton.setEnabled(true);
                    deleteButton.setEnabled(true);
                    repository.observeProfile().observe(this, this::renderProfile);
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Secure profile storage could not be initialized.", exception);
                mainHandler.post(() -> showError(getString(R.string.profile_storage_error)));
            }
        });
    }

    private void renderProfile(@Nullable UserProfileEntity profile) {
        currentName = profile == null
                ? getString(R.string.login_user_name)
                : profile.displayName;
        currentPhone = profile == null
                ? getString(R.string.login_phone_number)
                : profile.phoneNumber;
        nameView.setText(currentName);
        detailNameView.setText(currentName);
        initialsView.setText(profileInitials(currentName));
        phoneView.setText(currentPhone.isEmpty()
                ? getString(R.string.profile_phone_not_set)
                : currentPhone);
    }

    private String profileInitials(String name) {
        String trimmedName = name.trim();
        if (trimmedName.isEmpty()) {
            return "P";
        }

        String[] parts = trimmedName.split("\\s+");
        String initials = parts[0].substring(0, 1);
        if (parts.length > 1) {
            initials += parts[parts.length - 1].substring(0, 1);
        }
        return initials.toUpperCase(Locale.ROOT);
    }

    private void showEditDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), 0);

        EditText nameInput = new EditText(this);
        nameInput.setHint(R.string.profile_name_hint);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameInput.setSingleLine(true);
        nameInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_NAME_LENGTH)});
        nameInput.setText(currentName);
        form.addView(nameInput);

        EditText phoneInput = new EditText(this);
        phoneInput.setHint(R.string.profile_phone_hint);
        phoneInput.setInputType(InputType.TYPE_CLASS_PHONE);
        phoneInput.setSingleLine(true);
        phoneInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_PHONE_LENGTH)});
        phoneInput.setText(currentPhone);
        LinearLayout.LayoutParams phoneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        phoneParams.topMargin = dp(8);
        form.addView(phoneInput, phoneParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.profile_edit_title)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setView(form);
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        nameInput.setError(getString(R.string.profile_name_required));
                        return;
                    }
                    saveProfile(name, phoneInput.getText().toString().trim(), dialog);
                }));
        dialog.show();
    }

    private void saveProfile(String name, String phone, AlertDialog dialog) {
        editButton.setEnabled(false);
        storageExecutor.execute(() -> {
            try {
                profileRepository.saveProfile(name, phone);
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    editButton.setEnabled(true);
                    clearError();
                    dialog.dismiss();
                    Toast.makeText(this, R.string.profile_saved, Toast.LENGTH_SHORT).show();
                });
            } catch (IllegalArgumentException exception) {
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        editButton.setEnabled(true);
                        showError(exception.getMessage());
                    }
                });
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Profile could not be saved.", exception);
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        editButton.setEnabled(true);
                        showError(getString(R.string.profile_operation_error));
                    }
                });
            }
        });
    }

    private void showLogoutConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.profile_logout_title)
                .setMessage(R.string.profile_logout_message)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.profile_logout_confirm, (dialog, which) -> {
                    AppLockManager.getInstance(this).markLocked();
                    returnToWelcome();
                })
                .show();
    }

    private void showDeleteAccountConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.profile_delete_account_title)
                .setMessage(R.string.profile_delete_account_message)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(
                        R.string.profile_delete_account_confirm,
                        (dialog, which) -> deleteLocalAccountData())
                .show();
    }

    private void deleteLocalAccountData() {
        editButton.setEnabled(false);
        logoutButton.setEnabled(false);
        deleteButton.setEnabled(false);
        clearError();
        storageExecutor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(getApplicationContext());
                database.getOpenHelper().getWritableDatabase();
                database.deleteAllUserData();
                SmsPreferences.reset(getApplicationContext());
                AppPreferences.reset(getApplicationContext());
                AppLockManager.getInstance(getApplicationContext()).resetToDefaults();
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    AppCompatDelegate.setDefaultNightMode(
                            AppPreferences.getThemeMode(getApplicationContext()));
                    Toast.makeText(
                            this,
                            R.string.profile_delete_account_done,
                            Toast.LENGTH_SHORT).show();
                    returnToWelcome();
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Local account data could not be deleted.", exception);
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    editButton.setEnabled(true);
                    logoutButton.setEnabled(true);
                    deleteButton.setEnabled(true);
                    showError(getString(R.string.profile_delete_account_error));
                });
            }
        });
    }

    private void returnToWelcome() {
        Intent welcomeIntent = new Intent(this, MainActivity.class);
        welcomeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(welcomeIntent);
        finish();
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    private void clearError() {
        errorView.setText("");
        errorView.setVisibility(View.GONE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onAuthenticationCancelled() {
        finish();
    }

    @Override
    protected void onDestroy() {
        storageExecutor.shutdown();
        super.onDestroy();
    }
}
