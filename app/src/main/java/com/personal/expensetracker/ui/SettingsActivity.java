package com.personal.expensetracker.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.security.AppLockManager;
import com.personal.expensetracker.security.AppPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SettingsActivity extends SecureActivity {
    private static final String TAG = "SettingsActivity";
    private static final String LATEST_RELEASE_URL =
            "https://api.github.com/repos/Mr-Bold/ExpenseTracker/releases/latest";
    private static final String RELEASE_PATH_PREFIX =
            "/Mr-Bold/ExpenseTracker/releases/";
    private static final int MAX_RESPONSE_CHARACTERS = 256 * 1024;
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 10_000;
    private static final int[] THEME_MODES = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES
    };

    private final ExecutorService updateExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private AppLockManager lockManager;
    private TextView lockTimeoutValue;
    private TextView themeValue;
    private TextView updateStatus;
    private SwitchMaterial hideBalancesToggle;
    private MaterialButton checkUpdatesButton;
    private MaterialButton openReleaseButton;
    @Nullable
    private String installedVersion;
    @Nullable
    private String releaseUrl;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        lockManager = AppLockManager.getInstance(this);
        lockTimeoutValue = findViewById(R.id.settings_lock_timeout_value);
        themeValue = findViewById(R.id.settings_theme_value);
        updateStatus = findViewById(R.id.settings_update_status);
        hideBalancesToggle = findViewById(R.id.settings_hide_balances_toggle);
        checkUpdatesButton = findViewById(R.id.settings_check_update_button);
        openReleaseButton = findViewById(R.id.settings_open_release_button);

        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.settings_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        findViewById(R.id.settings_lock_timeout).setOnClickListener(
                view -> AppLockTimeoutDialog.show(this, this::renderSettings));
        findViewById(R.id.settings_theme_card).setOnClickListener(
                view -> showThemeDialog());
        findViewById(R.id.settings_sms_card).setOnClickListener(
                view -> startActivity(new Intent(this, SmsSettingsActivity.class)));
        findViewById(R.id.settings_backup_card).setOnClickListener(
                view -> startActivity(new Intent(this, BackupRestoreActivity.class)));
        hideBalancesToggle.setChecked(AppPreferences.areDashboardBalancesHidden(this));
        hideBalancesToggle.setOnCheckedChangeListener((button, checked) ->
                AppPreferences.setDashboardBalancesHidden(this, checked));
        renderAppVersion();

        checkUpdatesButton.setOnClickListener(view -> checkForUpdates());
        openReleaseButton.setOnClickListener(view -> openReleasePage());
        requestUnlock(this::renderSettings);
    }

    private void renderSettings() {
        String[] options = getResources().getStringArray(R.array.lock_timeout_options);
        lockTimeoutValue.setText(getString(
                R.string.settings_lock_timeout_value,
                options[lockManager.getTimeoutIndex()]));
        int mode = AppPreferences.getThemeMode(this);
        int optionIndex = getThemeOptionIndex(mode);
        String[] themeOptions = getResources().getStringArray(R.array.settings_theme_options);
        themeValue.setText(getString(R.string.settings_theme_current, themeOptions[optionIndex]));
    }

    private void showThemeDialog() {
        String[] options = getResources().getStringArray(R.array.settings_theme_options);
        int selectedIndex = getThemeOptionIndex(AppPreferences.getThemeMode(this));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.settings_theme_dialog_title)
                .setSingleChoiceItems(options, selectedIndex, (shownDialog, which) -> {
                    if (which < 0 || which >= THEME_MODES.length) {
                        return;
                    }
                    int selectedMode = THEME_MODES[which];
                    AppPreferences.setThemeMode(this, selectedMode);
                    shownDialog.dismiss();
                    AppCompatDelegate.setDefaultNightMode(selectedMode);
                })
                .setNegativeButton(R.string.account_cancel, null)
                .create();
        dialog.show();
    }

    private int getThemeOptionIndex(int mode) {
        for (int index = 0; index < THEME_MODES.length; index++) {
            if (THEME_MODES[index] == mode) {
                return index;
            }
        }
        return 0;
    }

    private void checkForUpdates() {
        checkUpdatesButton.setEnabled(false);
        openReleaseButton.setVisibility(View.GONE);
        releaseUrl = null;
        updateStatus.setVisibility(View.VISIBLE);
        updateStatus.setText(R.string.settings_update_checking);
        updateExecutor.execute(() -> {
            UpdateCheckResult result;
            try {
                result = fetchLatestRelease();
            } catch (IOException | JSONException exception) {
                Log.w(TAG, "GitHub release information could not be checked.", exception);
                result = new UpdateCheckResult(R.string.settings_update_failed, null, null);
            }

            UpdateCheckResult finalResult = result;
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                checkUpdatesButton.setEnabled(true);
                updateStatus.setText(finalResult.version == null
                        ? getString(finalResult.messageResource)
                        : getString(finalResult.messageResource, finalResult.version));
                if (finalResult.updateAvailable) {
                    releaseUrl = finalResult.releaseUrl;
                    openReleaseButton.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    private UpdateCheckResult fetchLatestRelease() throws IOException, JSONException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(LATEST_RELEASE_URL).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "Buildo-Android");
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");

            int responseCode = connection.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                return new UpdateCheckResult(R.string.settings_update_no_release, null, null);
            }
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub returned HTTP " + responseCode + ".");
            }

            String responseBody = readResponse(connection);
            JSONObject release = new JSONObject(responseBody);
            String tagName = release.getString("tag_name");
            String htmlUrl = release.getString("html_url");
            if (!isTrustedReleaseUrl(htmlUrl)) {
                throw new JSONException("GitHub returned an unexpected release URL.");
            }

            String latestVersion = normalizeVersion(tagName);
            if (installedVersion == null) {
                throw new JSONException("The installed app version is unavailable.");
            }
            String currentVersion = normalizeVersion(installedVersion);
            boolean updateAvailable = compareVersions(latestVersion, currentVersion) > 0;
            return new UpdateCheckResult(
                    updateAvailable
                            ? R.string.settings_update_available
                            : R.string.settings_update_current,
                    latestVersion,
                    updateAvailable ? htmlUrl : null);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String readResponse(HttpURLConnection connection) throws IOException {
        StringBuilder response = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                connection.getInputStream(),
                StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
                if (response.length() > MAX_RESPONSE_CHARACTERS) {
                    throw new IOException("The GitHub release response was too large.");
                }
            }
        }
        return response.toString();
    }

    private void renderAppVersion() {
        try {
            PackageInfo packageInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            installedVersion = packageInfo.versionName;
            if (installedVersion == null || installedVersion.trim().isEmpty()) {
                installedVersion = null;
                Log.e(TAG, "Installed app version is empty.");
                ((TextView) findViewById(R.id.settings_app_version))
                        .setText(R.string.settings_app_version_unavailable);
                return;
            }
            ((TextView) findViewById(R.id.settings_app_version)).setText(
                    getString(R.string.settings_app_version, installedVersion));
        } catch (PackageManager.NameNotFoundException exception) {
            Log.e(TAG, "Installed app version could not be read.", exception);
            ((TextView) findViewById(R.id.settings_app_version))
                    .setText(R.string.settings_app_version_unavailable);
        }
    }

    private boolean isTrustedReleaseUrl(String value) {
        Uri uri = Uri.parse(value);
        return "https".equalsIgnoreCase(uri.getScheme())
                && "github.com".equalsIgnoreCase(uri.getHost())
                && uri.getPath() != null
                && uri.getPath().startsWith(RELEASE_PATH_PREFIX);
    }

    private String normalizeVersion(String value) throws JSONException {
        String version = value.trim().replaceFirst("^[vV]", "");
        if (!version.matches("\\d+(\\.\\d+){0,3}([+-].*)?")) {
            throw new JSONException("The release version is not a numeric version.");
        }
        int suffixIndex = version.indexOf('-');
        if (suffixIndex < 0) {
            suffixIndex = version.indexOf('+');
        }
        return suffixIndex < 0 ? version : version.substring(0, suffixIndex);
    }

    private int compareVersions(String first, String second) throws JSONException {
        String[] firstParts = first.split("\\.");
        String[] secondParts = second.split("\\.");
        for (int index = 0; index < 4; index++) {
            long firstPart = parseVersionPart(firstParts, index);
            long secondPart = parseVersionPart(secondParts, index);
            if (firstPart != secondPart) {
                return Long.compare(firstPart, secondPart);
            }
        }
        return 0;
    }

    private long parseVersionPart(String[] parts, int index) throws JSONException {
        if (index >= parts.length) {
            return 0;
        }
        try {
            return Long.parseLong(parts[index]);
        } catch (NumberFormatException exception) {
            throw new JSONException("The release version contains an invalid number.");
        }
    }

    private void openReleasePage() {
        if (releaseUrl == null) {
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)));
        } catch (ActivityNotFoundException exception) {
            Log.w(TAG, "No activity can open the GitHub release page.", exception);
            updateStatus.setText(R.string.settings_release_open_failed);
        }
    }

    private static final class UpdateCheckResult {
        private final int messageResource;
        @Nullable
        private final String version;
        @Nullable
        private final String releaseUrl;
        private final boolean updateAvailable;

        private UpdateCheckResult(
                int messageResource,
                @Nullable String version,
                @Nullable String releaseUrl) {
            this.messageResource = messageResource;
            this.version = version;
            this.releaseUrl = releaseUrl;
            this.updateAvailable = releaseUrl != null;
        }
    }

    @Override
    protected void onAuthenticationCancelled() {
        finish();
    }

    @Override
    protected void onDestroy() {
        updateExecutor.shutdown();
        super.onDestroy();
    }
}
