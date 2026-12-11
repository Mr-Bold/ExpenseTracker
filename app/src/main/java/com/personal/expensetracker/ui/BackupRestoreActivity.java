package com.personal.expensetracker.ui;

import android.content.ContentResolver;
import android.database.SQLException;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.BackupCrypto;
import com.personal.expensetracker.data.BackupRepository;
import com.personal.expensetracker.security.SmsPreferences;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.GeneralSecurityException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BackupRestoreActivity extends SecureActivity {
    private static final String TAG = "BackupRestoreActivity";
    private static final int BUFFER_SIZE = 8 * 1024;

    private final ExecutorService backupExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private MaterialButton createButton;
    private MaterialButton restoreButton;
    private TextView statusView;
    private ActivityResultLauncher<String> createBackupLauncher;
    private ActivityResultLauncher<String[]> restoreBackupLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup_restore);

        createButton = findViewById(R.id.backup_create_button);
        restoreButton = findViewById(R.id.backup_restore_button);
        statusView = findViewById(R.id.backup_status);
        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.backup_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());

        createBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/octet-stream"),
                uri -> {
                    if (uri != null) {
                        showCreatePasswordDialog(uri);
                    }
                });
        restoreBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        showRestorePasswordDialog(uri);
                    }
                });

        createButton.setOnClickListener(view -> launchCreateBackup());
        restoreButton.setOnClickListener(view -> restoreBackupLauncher.launch(
                new String[]{"application/octet-stream"}));
        requestUnlock(() -> {
        });
    }

    private void launchCreateBackup() {
        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                .format(new Date());
        createBackupLauncher.launch("ExpenseTracker-backup-" + timestamp + ".bdo");
    }

    private void showCreatePasswordDialog(Uri destination) {
        LinearLayout form = createPasswordForm(true);
        EditText passwordInput = (EditText) form.getChildAt(0);
        EditText confirmationInput = (EditText) form.getChildAt(1);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.backup_create)
                .setMessage(R.string.backup_password_required)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, (ignored, which) ->
                        deleteEmptyBackup(destination))
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    char[] password = readPassword(passwordInput);
                    char[] confirmation = readPassword(confirmationInput);
                    if (password.length < BackupCrypto.MIN_PASSWORD_LENGTH) {
                        Arrays.fill(password, '\0');
                        Arrays.fill(confirmation, '\0');
                        passwordInput.setError(getString(R.string.backup_password_required));
                        return;
                    }
                    if (!Arrays.equals(password, confirmation)) {
                        Arrays.fill(password, '\0');
                        Arrays.fill(confirmation, '\0');
                        confirmationInput.setError(getString(R.string.backup_password_mismatch));
                        return;
                    }
                    Arrays.fill(confirmation, '\0');
                    passwordInput.getText().clear();
                    confirmationInput.getText().clear();
                    dialog.dismiss();
                    createBackup(destination, password);
                }));
        dialog.setOnCancelListener(ignored -> deleteEmptyBackup(destination));
        dialog.setOnDismissListener(ignored -> {
            passwordInput.getText().clear();
            confirmationInput.getText().clear();
        });
        dialog.show();
    }

    private void showRestorePasswordDialog(Uri source) {
        LinearLayout form = createPasswordForm(false);
        EditText passwordInput = (EditText) form.getChildAt(0);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.backup_restore)
                .setMessage(R.string.backup_password_hint)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    char[] password = readPassword(passwordInput);
                    if (password.length < BackupCrypto.MIN_PASSWORD_LENGTH) {
                        Arrays.fill(password, '\0');
                        passwordInput.setError(getString(R.string.backup_password_required));
                        return;
                    }
                    passwordInput.getText().clear();
                    dialog.dismiss();
                    prepareRestore(source, password);
                }));
        dialog.setOnDismissListener(ignored -> passwordInput.getText().clear());
        dialog.show();
    }

    private LinearLayout createPasswordForm(boolean includeConfirmation) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), 0);
        form.addView(createPasswordInput(R.string.backup_password_hint));
        if (includeConfirmation) {
            EditText confirmation = createPasswordInput(R.string.backup_password_confirm_hint);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(12);
            form.addView(confirmation, params);
        }
        return form;
    }

    private EditText createPasswordInput(int hintResource) {
        EditText input = new EditText(this);
        input.setHint(hintResource);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setSingleLine(true);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return input;
    }

    private char[] readPassword(EditText input) {
        Editable editable = input.getText();
        char[] password = new char[editable.length()];
        editable.getChars(0, editable.length(), password, 0);
        return password;
    }

    private void createBackup(Uri destination, char[] password) {
        setBusy(true);
        backupExecutor.execute(() -> {
            byte[] encrypted = null;
            try {
                AppDatabase database = getDatabase();
                BackupRepository repository = new BackupRepository(database);
                encrypted = repository.createEncryptedBackup(password);
                ContentResolver resolver = getContentResolver();
                try (OutputStream output = resolver.openOutputStream(destination, "wt")) {
                    if (output == null) {
                        throw new IOException("Unable to open the selected backup file.");
                    }
                    output.write(encrypted);
                    output.flush();
                }
                showResult(R.string.backup_created);
            } catch (GeneralSecurityException
                     | IOException
                     | JSONException
                     | SQLException
                     | IllegalStateException
                     | IllegalArgumentException exception) {
                Log.e(TAG, "Encrypted backup could not be created.", exception);
                showResult(R.string.backup_create_error);
            } finally {
                Arrays.fill(password, '\0');
                if (encrypted != null) {
                    Arrays.fill(encrypted, (byte) 0);
                }
            }
        });
    }

    private void prepareRestore(Uri source, char[] password) {
        setBusy(true);
        backupExecutor.execute(() -> {
            byte[] encrypted = null;
            try {
                encrypted = readBackup(source);
                BackupRepository.RestorePreview preview =
                        BackupRepository.prepareRestore(encrypted, password);
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setBusy(false);
                    showRestoreConfirmation(preview);
                });
            } catch (GeneralSecurityException exception) {
                Log.w(TAG, "Backup authentication failed.", exception);
                showResult(R.string.backup_wrong_password);
            } catch (JSONException | IOException | IllegalArgumentException exception) {
                Log.e(TAG, "Selected file is not a valid ExpenseTracker backup.", exception);
                showResult(R.string.backup_invalid_file);
            } finally {
                Arrays.fill(password, '\0');
                if (encrypted != null) {
                    Arrays.fill(encrypted, (byte) 0);
                }
            }
        });
    }

    private void showRestoreConfirmation(BackupRepository.RestorePreview preview) {
        String message = getString(
                R.string.backup_restore_preview,
                preview.getRecordCount(),
                preview.getAccountCount(),
                preview.getTransactionCount())
                + "\n\n"
                + getString(R.string.backup_restore_warning);
        new AlertDialog.Builder(this)
                .setTitle(R.string.backup_restore)
                .setMessage(message)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.backup_restore_confirm, (dialog, which) ->
                        restore(preview))
                .show();
    }

    private void restore(BackupRepository.RestorePreview preview) {
        SmsPreferences.setEnabled(this, false);
        setBusy(true);
        backupExecutor.execute(() -> {
            try {
                BackupRepository repository = new BackupRepository(getDatabase());
                repository.restore(preview);
                showResult(R.string.backup_restored);
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException
                     | IllegalArgumentException exception) {
                Log.e(TAG, "Finance backup restore failed; transaction was rolled back.", exception);
                showResult(R.string.backup_restore_error);
            }
        });
    }

    private AppDatabase getDatabase()
            throws GeneralSecurityException, IOException {
        AppDatabase database = AppDatabase.getInstance(getApplicationContext());
        database.getOpenHelper().getWritableDatabase();
        return database;
    }

    private byte[] readBackup(Uri source) throws IOException {
        ContentResolver resolver = getContentResolver();
        try (InputStream input = resolver.openInputStream(source);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) {
                throw new IOException("Unable to open the selected backup file.");
            }
            byte[] buffer = new byte[BUFFER_SIZE];
            int totalBytes = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                totalBytes += count;
                if (totalBytes > BackupCrypto.MAX_BACKUP_BYTES) {
                    throw new IOException("Selected backup file is too large.");
                }
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private void deleteEmptyBackup(Uri destination) {
        try {
            getContentResolver().delete(destination, null, null);
        } catch (IllegalArgumentException | SecurityException exception) {
            Log.w(TAG, "An unused empty backup file could not be removed.", exception);
        }
    }

    private void setBusy(boolean busy) {
        createButton.setEnabled(!busy);
        restoreButton.setEnabled(!busy);
        if (busy) {
            statusView.setVisibility(View.VISIBLE);
            statusView.setText(R.string.backup_working);
        } else {
            statusView.setText("");
            statusView.setVisibility(View.GONE);
        }
    }

    private void showResult(int messageResource) {
        mainHandler.post(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            createButton.setEnabled(true);
            restoreButton.setEnabled(true);
            statusView.setVisibility(View.VISIBLE);
            statusView.setText(messageResource);
            Toast.makeText(this, messageResource, Toast.LENGTH_LONG).show();
        });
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
        backupExecutor.shutdown();
        super.onDestroy();
    }
}
