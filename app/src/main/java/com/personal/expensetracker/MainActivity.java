package com.personal.expensetracker;

import android.content.Intent;
import android.database.SQLException;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.personal.expensetracker.R;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.RecentActivityItem;
import com.personal.expensetracker.data.ReportTotals;
import com.personal.expensetracker.data.TransactionRepository;
import com.personal.expensetracker.ui.AccountsActivity;
import com.personal.expensetracker.ui.BudgetsActivity;
import com.personal.expensetracker.ui.MoreActivity;
import com.personal.expensetracker.ui.ProfileActivity;
import com.personal.expensetracker.ui.SmsReviewActivity;
import com.personal.expensetracker.ui.TransactionsActivity;
import com.personal.expensetracker.security.AppPreferences;
import com.personal.expensetracker.util.Money;
import com.google.android.material.card.MaterialCardView;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends SecureActivity {
    private static final String TAG = "MainActivity";
    private static final long SPLASH_ANIMATION_DURATION_MS = 1_000L;

    private final ExecutorService dashboardExecutor = Executors.newSingleThreadExecutor();
    private ImageView splashLogo;
    private View splashScreen;
    private View loginContent;
    private View dashboardContent;
    private boolean splashVisible = true;
    private boolean dashboardMetricsRequested;
    private boolean hasDashboardBalance;
    private long dashboardBalancePesewas;
    private boolean hasMonthlyTotals;
    private ReportTotals monthlyTotals;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        splashLogo = findViewById(R.id.splash_logo);
        splashScreen = findViewById(R.id.splash_screen);
        loginContent = findViewById(R.id.login_content);
        dashboardContent = findViewById(R.id.dashboard_content);

        findViewById(R.id.sign_in_button).setOnClickListener(
                view -> requestUnlock(this::showDashboard));
        findViewById(R.id.dashboard_accounts_button).setOnClickListener(
                view -> startActivity(new Intent(this, AccountsActivity.class)));
        findViewById(R.id.dashboard_transactions_button).setOnClickListener(
                view -> startActivity(new Intent(this, TransactionsActivity.class)));
        findViewById(R.id.dashboard_budgets_button).setOnClickListener(
                view -> startActivity(new Intent(this, BudgetsActivity.class)));
        findViewById(R.id.dashboard_see_all).setOnClickListener(
                view -> startActivity(new Intent(this, MoreActivity.class)));
        findViewById(R.id.dashboard_notifications).setOnClickListener(
                view -> startActivity(new Intent(this, SmsReviewActivity.class)));
        findViewById(R.id.dashboard_profile).setOnClickListener(
                view -> startActivity(new Intent(this, ProfileActivity.class)));

        splashLogo.setAlpha(0f);
        splashLogo.setScaleX(0.9f);
        splashLogo.setScaleY(0.9f);
        splashLogo.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(SPLASH_ANIMATION_DURATION_MS)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(this::showHome)
                .start();
    }

    private void showHome() {
        if (!splashVisible) {
            return;
        }
        splashVisible = false;
        splashScreen.setVisibility(View.GONE);
        loginContent.setVisibility(View.VISIBLE);

    }

    private void showDashboard() {
        loginContent.setVisibility(View.GONE);
        dashboardContent.setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.dashboard_greeting))
                .setText(getString(getGreetingStringResource()));
        loadPlanningMetrics();
    }

    private void loadPlanningMetrics() {
        if (dashboardMetricsRequested) {
            return;
        }
        dashboardMetricsRequested = true;
        dashboardExecutor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(getApplicationContext());
                database.getOpenHelper().getWritableDatabase();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    database.accountDao().observeActiveCurrentBalancePesewas().observe(
                            this,
                            total -> setMetric(R.id.dashboard_balance_value, total));
                    Calendar monthStart = Calendar.getInstance();
                    monthStart.set(Calendar.DAY_OF_MONTH, 1);
                    monthStart.set(Calendar.HOUR_OF_DAY, 0);
                    monthStart.set(Calendar.MINUTE, 0);
                    monthStart.set(Calendar.SECOND, 0);
                    monthStart.set(Calendar.MILLISECOND, 0);
                    Calendar nextMonth = (Calendar) monthStart.clone();
                    nextMonth.add(Calendar.MONTH, 1);
                    database.reportDao().observeTotals(
                            monthStart.getTimeInMillis(),
                            nextMonth.getTimeInMillis()).observe(this, this::renderMonthlyTotals);
                    database.smsDao().observeCandidates().observe(
                            this,
                            candidates -> setNotificationCount(candidates.size()));
                    database.transactionDao().observeRecentActivities().observe(
                            this,
                            this::renderRecentActivities);
                    database.profileDao().observeProfile().observe(this, profile -> {
                        String displayName = profile == null
                                ? getString(R.string.login_user_name)
                                : profile.displayName;
                        TextView avatar = findViewById(R.id.dashboard_profile);
                        avatar.setText(getProfileInitial(displayName));
                        avatar.setContentDescription(getString(
                                R.string.dashboard_profile_named_description,
                                displayName));
                        ((TextView) findViewById(R.id.dashboard_user_name))
                                .setText(getDashboardName(displayName));
                    });
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Dashboard planning metrics could not be loaded.", exception);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        dashboardMetricsRequested = false;
                        Toast.makeText(
                                this,
                                R.string.planning_storage_error,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void setMetric(int viewId, @Nullable Long amountPesewas) {
        if (viewId == R.id.dashboard_balance_value) {
            dashboardBalancePesewas = amountPesewas == null ? 0 : amountPesewas;
            hasDashboardBalance = true;
            renderDashboardBalances();
        }
    }

    private void renderMonthlyTotals(@Nullable ReportTotals totals) {
        monthlyTotals = totals;
        hasMonthlyTotals = true;
        renderDashboardBalances();
    }

    private void renderDashboardBalances() {
        boolean hideBalances = AppPreferences.areDashboardBalancesHidden(this);
        String hiddenAmount = getString(R.string.dashboard_amount_hidden);
        if (hasDashboardBalance) {
            ((TextView) findViewById(R.id.dashboard_balance_value)).setText(
                    hideBalances
                            ? hiddenAmount
                            : Money.formatCedis(dashboardBalancePesewas));
        }
        if (hasMonthlyTotals) {
            long incomePesewas = monthlyTotals == null ? 0 : monthlyTotals.incomePesewas;
            long expensePesewas = monthlyTotals == null ? 0 : monthlyTotals.expensePesewas;
            ((TextView) findViewById(R.id.dashboard_month_income_value))
                    .setText(hideBalances
                            ? "+ " + hiddenAmount
                            : "+ " + Money.formatCedis(incomePesewas));
            ((TextView) findViewById(R.id.dashboard_month_expenses_value))
                    .setText(hideBalances
                            ? "- " + hiddenAmount
                            : "- " + Money.formatCedis(expensePesewas));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderDashboardBalances();
    }

    private int getGreetingStringResource() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) {
            return R.string.dashboard_greeting_morning;
        }
        return hour < 17
                ? R.string.dashboard_greeting_afternoon
                : R.string.dashboard_greeting_evening;
    }

    private void renderRecentActivities(List<RecentActivityItem> activities) {
        LinearLayout activityList = findViewById(R.id.dashboard_recent_list);
        TextView emptyState = findViewById(R.id.dashboard_recent_empty);
        activityList.removeAllViews();
        emptyState.setVisibility(activities.isEmpty() ? View.VISIBLE : View.GONE);
        for (RecentActivityItem activity : activities) {
            activityList.addView(createRecentActivityCard(activity));
        }
    }

    private MaterialCardView createRecentActivityCard(RecentActivityItem activity) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(13));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(9);
        card.setLayoutParams(cardParams);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(13), dp(10), dp(13), dp(10));
        card.addView(content);

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(android.view.Gravity.CENTER_VERTICAL);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(heading);

        TextView title = new TextView(this);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1));
        title.setText(activity.title);
        title.setTextColor(getColor(R.color.ui_242424));
        title.setTextSize(16);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.addView(title);

        boolean expense = TransactionRepository.TYPE_EXPENSE.equals(activity.transactionType);
        boolean income = TransactionRepository.TYPE_INCOME.equals(activity.transactionType)
                || "SAVINGS".equals(activity.activityType);
        String amountPrefix = expense ? "- " : income ? "+ " : "";
        TextView amount = new TextView(this);
        amount.setText(amountPrefix + Money.formatCedis(activity.amountPesewas));
        amount.setTextColor(expense ? getColor(R.color.ui_b42b2b) : income ? getColor(R.color.ui_287a42) : getColor(R.color.ui_704900));
        amount.setTextSize(16);
        amount.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.addView(amount);

        TextView detail = new TextView(this);
        detail.setText(activity.detail);
        detail.setTextColor(getColor(R.color.ui_666666));
        detail.setTextSize(16);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(3);
        content.addView(detail, detailParams);

        TextView date = new TextView(this);
        date.setText(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(activity.activityDate)));
        date.setTextColor(getColor(R.color.ui_888888));
        date.setTextSize(16);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        dateParams.topMargin = dp(5);
        content.addView(date, dateParams);

        return card;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void setNotificationCount(int count) {
        TextView badge = findViewById(R.id.dashboard_notification_badge);
        View notificationButton = findViewById(R.id.dashboard_notifications);
        badge.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        if (count > 0) {
            badge.setText(count > 99
                    ? getString(R.string.dashboard_notification_count_overflow)
                    : String.valueOf(count));
            notificationButton.setContentDescription(getString(
                    R.string.dashboard_notifications_pending,
                    count));
        } else {
            notificationButton.setContentDescription(
                    getString(R.string.dashboard_notifications_empty));
        }
    }

    private String getProfileInitial(String displayName) {
        String normalizedName = displayName.trim();
        if (normalizedName.isEmpty()) {
            return "?";
        }
        int firstCodePoint = normalizedName.codePointAt(0);
        return new String(Character.toChars(firstCodePoint))
                .toUpperCase(java.util.Locale.getDefault());
    }

    private String getDashboardName(String displayName) {
        String normalizedName = displayName.trim();
        if (normalizedName.isEmpty()) {
            return getString(R.string.dashboard_name_fallback);
        }
        int firstSpace = normalizedName.indexOf(' ');
        return firstSpace < 0 ? normalizedName : normalizedName.substring(0, firstSpace);
    }

    @Override
    protected void onAuthenticationCancelled() {
        loginContent.setVisibility(View.VISIBLE);
        dashboardContent.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        dashboardExecutor.shutdown();
        super.onDestroy();
    }
}