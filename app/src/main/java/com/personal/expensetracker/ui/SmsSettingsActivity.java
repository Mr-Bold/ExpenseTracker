package com.personal.expensetracker.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.SQLException;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.SmsRepository;
import com.personal.expensetracker.data.SmsSenderEntity;
import com.personal.expensetracker.security.SmsPreferences;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SmsSettingsActivity extends SecureActivity {
    private static final String TAG = "SmsSettingsActivity";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private SmsRepository smsRepository;
    private LinearLayout senderList;
    private TextView emptyState;
    private TextView errorView;
    private MaterialButton toggleButton;
    private MaterialButton notificationsButton;
    private List<SmsSenderEntity> senders = new ArrayList<>();
    private ActivityResultLauncher<String> receiveSmsPermissionLauncher;
    private ActivityResultLauncher<String> notificationPermissionLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sms_settings);

        senderList = findViewById(R.id.sms_senders_list);
        emptyState = findViewById(R.id.sms_senders_empty);
        errorView = findViewById(R.id.sms_settings_error);
        toggleButton = findViewById(R.id.sms_toggle_button);
        notificationsButton = findViewById(R.id.sms_notifications_button);

        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.sms_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        toggleButton.setEnabled(false);
        findViewById(R.id.sms_add_sender_button).setEnabled(false);
        findViewById(R.id.sms_review_button).setEnabled(false);
        toggleButton.setOnClickListener(view -> toggleRecognition());
        notificationsButton.setOnClickListener(view -> requestNotificationPermission());
        findViewById(R.id.sms_add_sender_button).setOnClickListener(
                view -> showAddSenderDialog());
        findViewById(R.id.sms_review_button).setOnClickListener(view ->
                startActivity(new Intent(this, SmsReviewActivity.class)));

        receiveSmsPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted && !senders.isEmpty()) {
                        SmsPreferences.setEnabled(this, true);
                        clearError();
                        requestNotificationPermission();
                    } else {
                        SmsPreferences.setEnabled(this, false);
                        showError(getString(R.string.sms_permission_denied));
                    }
                    updateRecognitionButton();
                });
        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> Toast.makeText(
                        this,
                        granted
                                ? R.string.sms_notifications_enabled
                                : R.string.sms_notifications_denied,
                        Toast.LENGTH_SHORT).show());

        requestUnlock(this::initializeStorage);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (smsRepository != null) {
            if (SmsPreferences.isEnabled(this) && !hasReceiveSmsPermission()) {
                SmsPreferences.setEnabled(this, false);
            }
            updateRecognitionButton();
        }
    }

    private void initializeStorage() {
        storageExecutor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(getApplicationContext());
                database.getOpenHelper().getWritableDatabase();
                SmsRepository repository = new SmsRepository(database);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    smsRepository = repository;
                    toggleButton.setEnabled(true);
                    findViewById(R.id.sms_add_sender_button).setEnabled(true);
                    findViewById(R.id.sms_review_button).setEnabled(true);
                    smsRepository.observeSenders().observe(this, this::renderSenders);
                    smsRepository.observeCandidates().observe(this, candidates -> {
                        MaterialButton reviewButton = findViewById(R.id.sms_review_button);
                        reviewButton.setText(getString(
                                R.string.sms_review_pending_count,
                                candidates.size()));
                    });
                    updateRecognitionButton();
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "SMS settings storage could not be initialized.", exception);
                new Handler(Looper.getMainLooper()).post(() -> showError(
                        getString(R.string.sms_storage_error)));
            }
        });
    }

    private void renderSenders(List<SmsSenderEntity> updatedSenders) {
        senders = new ArrayList<>(updatedSenders);
        if (senders.isEmpty() && SmsPreferences.isEnabled(this)) {
            SmsPreferences.setEnabled(this, false);
        }
        senderList.removeAllViews();
        emptyState.setVisibility(senders.isEmpty() ? View.VISIBLE : View.GONE);
        for (SmsSenderEntity sender : senders) {
            senderList.addView(createSenderCard(sender));
        }
        updateRecognitionButton();
    }

    private MaterialCardView createSenderCard(SmsSenderEntity sender) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(12));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(12), dp(8), dp(8), dp(8));
        card.addView(row);

        TextView address = new TextView(this);
        address.setText(sender.senderAddress);
        address.setTextColor(getColor(R.color.ui_222222));
        address.setTextSize(16);
        row.addView(address, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1));

        MaterialButton remove = new MaterialButton(this);
        remove.setText(R.string.sms_remove_sender);
        remove.setTextSize(16);
        remove.setMinHeight(dp(36));
        remove.setInsetTop(0);
        remove.setInsetBottom(0);
        remove.setCornerRadius(dp(10));
        remove.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.ui_f2e5e3)));
        remove.setOnClickListener(view -> confirmRemoveSender(sender));
        row.addView(remove);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(8);
        card.setLayoutParams(cardParams);
        return card;
    }

    private void showAddSenderDialog() {
        EditText senderInput = new EditText(this);
        senderInput.setHint(R.string.sms_sender_hint);
        senderInput.setInputType(InputType.TYPE_CLASS_TEXT);
        senderInput.setSingleLine(true);
        LinearLayout form = new LinearLayout(this);
        form.setPadding(dp(24), dp(8), dp(24), 0);
        form.addView(senderInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.sms_add_sender)
                .setMessage(R.string.sms_sender_dialog_message)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String address = senderInput.getText().toString().trim();
                    if (address.isEmpty()) {
                        senderInput.setError(getString(R.string.sms_sender_required));
                        return;
                    }
                    runStorageOperation(
                            () -> smsRepository.addSender(address),
                            R.string.sms_sender_added);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void confirmRemoveSender(SmsSenderEntity sender) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.sms_remove_sender_title)
                .setMessage(getString(R.string.sms_remove_sender_message, sender.senderAddress))
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.sms_remove_sender, (dialog, which) ->
                        runStorageOperation(
                                () -> smsRepository.deleteSender(sender.id),
                                R.string.sms_sender_removed))
                .show();
    }

    private void toggleRecognition() {
        if (SmsPreferences.isEnabled(this)) {
            SmsPreferences.setEnabled(this, false);
            updateRecognitionButton();
            Toast.makeText(this, R.string.sms_recognition_disabled, Toast.LENGTH_SHORT).show();
            return;
        }
        if (senders.isEmpty()) {
            showError(getString(R.string.sms_add_sender_before_enable));
            return;
        }
        if (hasReceiveSmsPermission()) {
            SmsPreferences.setEnabled(this, true);
            clearError();
            updateRecognitionButton();
            requestNotificationPermission();
            return;
        }
        receiveSmsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else if (NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            Toast.makeText(this, R.string.sms_notifications_enabled, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.sms_notifications_denied, Toast.LENGTH_SHORT).show();
        }
    }

    private boolean hasReceiveSmsPermission() {
        return ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    private void updateRecognitionButton() {
        if (toggleButton == null) {
            return;
        }
        boolean enabled = SmsPreferences.isEnabled(this) && hasReceiveSmsPermission();
        toggleButton.setText(enabled ? R.string.sms_disable : R.string.sms_enable);
    }

    private void runStorageOperation(Runnable operation, int successMessage) {
        storageExecutor.execute(() -> {
            try {
                operation.run();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    clearError();
                    Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
                });
            } catch (IllegalArgumentException exception) {
                new Handler(Looper.getMainLooper()).post(() -> showError(exception.getMessage()));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "SMS settings operation failed.", exception);
                new Handler(Looper.getMainLooper()).post(() ->
                        showError(getString(R.string.sms_operation_error)));
            }
        });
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
