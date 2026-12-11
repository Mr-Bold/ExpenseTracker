package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.ReportBreakdown;
import com.personal.expensetracker.data.ReportDao;
import com.personal.expensetracker.data.ReportTotals;
import com.personal.expensetracker.util.Money;
import com.personal.expensetracker.util.ReportPeriod;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ReportsActivity extends SecureActivity {
    private static final String TAG = "ReportsActivity";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private ReportDao reportDao;
    private LinearLayout categoryList;
    private LinearLayout accountList;
    private TextView periodLabel;
    private TextView emptyState;
    private TextView errorView;
    private TextView incomeValue;
    private TextView expenseValue;
    private TextView netValue;
    private MaterialButton weekFilter;
    private MaterialButton monthFilter;
    private MaterialButton yearFilter;
    private MaterialButton customFilter;
    private LiveData<ReportTotals> totalsSource;
    private LiveData<List<ReportBreakdown>> categorySource;
    private LiveData<List<ReportBreakdown>> accountSource;
    private Observer<ReportTotals> totalsObserver;
    private Observer<List<ReportBreakdown>> categoryObserver;
    private Observer<List<ReportBreakdown>> accountObserver;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reports);

        categoryList = findViewById(R.id.report_category_list);
        accountList = findViewById(R.id.report_account_list);
        periodLabel = findViewById(R.id.report_period_label);
        emptyState = findViewById(R.id.report_empty);
        errorView = findViewById(R.id.report_error);
        incomeValue = findViewById(R.id.report_income_value);
        expenseValue = findViewById(R.id.report_expense_value);
        netValue = findViewById(R.id.report_net_value);
        weekFilter = findViewById(R.id.report_filter_week);
        monthFilter = findViewById(R.id.report_filter_month);
        yearFilter = findViewById(R.id.report_filter_year);
        customFilter = findViewById(R.id.report_filter_custom);

        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.report_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        setFiltersEnabled(false);
        weekFilter.setOnClickListener(view -> showCurrentWeek());
        monthFilter.setOnClickListener(view -> showCurrentMonth());
        yearFilter.setOnClickListener(view -> showCurrentYear());
        customFilter.setOnClickListener(view -> chooseCustomRange());
        requestUnlock(this::initializeStorage);
    }

    private void initializeStorage() {
        storageExecutor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(getApplicationContext());
                database.getOpenHelper().getWritableDatabase();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    reportDao = database.reportDao();
                    setFiltersEnabled(true);
                    showCurrentWeek();
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Report storage could not be initialized.", exception);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        errorView.setText(R.string.planning_storage_error);
                        errorView.setVisibility(View.VISIBLE);
                    }
                });
            }
        });
    }

    private void showCurrentWeek() {
        long now = System.currentTimeMillis();
        ReportPeriod.Range range = ReportPeriod.currentWeek(
                now,
                Locale.getDefault(),
                TimeZone.getDefault());
        setSelectedFilter(weekFilter);
        showRange(range, getString(
                R.string.report_period_week,
                formatRange(range.startMillis, range.endMillis - 1)));
    }

    private void showCurrentMonth() {
        long now = System.currentTimeMillis();
        ReportPeriod.Range range = ReportPeriod.currentMonth(
                now,
                Locale.getDefault(),
                TimeZone.getDefault());
        setSelectedFilter(monthFilter);
        showRange(range, getString(
                R.string.report_period_month,
                formatRange(range.startMillis, range.endMillis - 1)));
    }

    private void showCurrentYear() {
        long now = System.currentTimeMillis();
        ReportPeriod.Range range = ReportPeriod.currentYear(
                now,
                Locale.getDefault(),
                TimeZone.getDefault());
        setSelectedFilter(yearFilter);
        showRange(range, getString(
                R.string.report_period_year,
                formatRange(range.startMillis, range.endMillis - 1)));
    }

    private void chooseCustomRange() {
        Calendar today = Calendar.getInstance();
        showStartDatePicker(today);
    }

    private void showStartDatePicker(Calendar today) {
        new android.app.DatePickerDialog(
                this,
                (picker, year, month, day) -> {
                    Calendar start = Calendar.getInstance();
                    start.set(year, month, day);
                    showEndDatePicker(start, today);
                },
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH))
                .show();
    }

    private void showEndDatePicker(Calendar start, Calendar today) {
        new android.app.DatePickerDialog(
                this,
                (picker, year, month, day) -> {
                    try {
                        ReportPeriod.Range range = ReportPeriod.inclusiveDates(
                                start.get(Calendar.YEAR),
                                start.get(Calendar.MONTH),
                                start.get(Calendar.DAY_OF_MONTH),
                                year,
                                month,
                                day,
                                Locale.getDefault(),
                                TimeZone.getDefault());
                        setSelectedFilter(customFilter);
                        showRange(range, getString(
                                R.string.report_period_custom,
                                formatRange(range.startMillis, range.endMillis - 1)));
                    } catch (IllegalArgumentException exception) {
                        Toast.makeText(this, R.string.report_range_error, Toast.LENGTH_SHORT)
                                .show();
                    }
                },
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH))
                .show();
    }

    private void showRange(ReportPeriod.Range range, String label) {
        if (reportDao == null) {
            return;
        }
        removeCurrentObservers();
        periodLabel.setText(label);
        categoryList.removeAllViews();
        accountList.removeAllViews();

        totalsSource = reportDao.observeTotals(range.startMillis, range.endMillis);
        totalsObserver = this::renderTotals;
        totalsSource.observe(this, totalsObserver);

        categorySource = reportDao.observeByCategory(range.startMillis, range.endMillis);
        categoryObserver = items -> renderBreakdown(categoryList, items);
        categorySource.observe(this, categoryObserver);

        accountSource = reportDao.observeByAccount(range.startMillis, range.endMillis);
        accountObserver = items -> renderBreakdown(accountList, items);
        accountSource.observe(this, accountObserver);
    }

    private void renderTotals(@Nullable ReportTotals totals) {
        long income = totals == null ? 0 : totals.incomePesewas;
        long expenses = totals == null ? 0 : totals.expensePesewas;
        long net = income - expenses;
        incomeValue.setText(Money.formatCedis(income));
        expenseValue.setText(Money.formatCedis(expenses));
        netValue.setText(Money.formatCedis(net));
        netValue.setTextColor(net < 0 ? getColor(R.color.ui_b42b2b) : getColor(R.color.ui_287a42));
        boolean hasTransactions = totals != null && totals.transactionCount > 0;
        emptyState.setVisibility(hasTransactions ? View.GONE : View.VISIBLE);
        findViewById(R.id.report_results).setVisibility(
                hasTransactions ? View.VISIBLE : View.GONE);
    }

    private void renderBreakdown(
            LinearLayout container,
            @Nullable List<ReportBreakdown> items) {
        container.removeAllViews();
        if (items == null) {
            return;
        }
        for (ReportBreakdown item : items) {
            container.addView(createBreakdownCard(item));
        }
    }

    private MaterialCardView createBreakdownCard(ReportBreakdown item) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.addView(content);

        TextView label = new TextView(this);
        label.setText(item.label);
        label.setTextColor(getColor(R.color.ui_20252b));
        label.setTextSize(16);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(label);

        LinearLayout amounts = new LinearLayout(this);
        amounts.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams amountRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        amountRowParams.topMargin = dp(12);
        content.addView(amounts, amountRowParams);
        amounts.addView(createBreakdownValue(
                R.string.report_income,
                item.incomePesewas,
                getColor(R.color.ui_287a42)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        amounts.addView(createBreakdownValue(
                R.string.report_expenses,
                item.expensePesewas,
                getColor(R.color.ui_b42b2b)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout comparisonBar = createComparisonBar(
                item.incomePesewas,
                item.expensePesewas);
        if (comparisonBar != null) {
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(7));
            barParams.topMargin = dp(12);
            content.addView(comparisonBar, barParams);
        }

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(8);
        card.setLayoutParams(cardParams);
        return card;
    }

    private LinearLayout createBreakdownValue(int labelResource, long amountPesewas, int color) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, 0, dp(8), 0);

        TextView label = new TextView(this);
        label.setText(labelResource);
        label.setTextColor(getColor(R.color.ui_77716a));
        label.setTextSize(16);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        column.addView(label);

        TextView amount = new TextView(this);
        amount.setText(Money.formatCedis(amountPesewas));
        amount.setTextColor(color);
        amount.setTextSize(16);
        amount.setTypeface(null, android.graphics.Typeface.BOLD);
        amount.setMaxLines(1);
        amount.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        amountParams.topMargin = dp(3);
        column.addView(amount, amountParams);
        return column;
    }

    @Nullable
    private LinearLayout createComparisonBar(long income, long expenses) {
        double total = (double) income + (double) expenses;
        if (total <= 0) {
            return null;
        }

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundResource(R.drawable.report_bar_track_background);
        bar.setClipToOutline(true);

        View incomeSegment = new View(this);
        incomeSegment.setBackgroundResource(R.drawable.report_income_bar_background);
        bar.addView(incomeSegment, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                (float) (income / total)));

        View expenseSegment = new View(this);
        expenseSegment.setBackgroundResource(R.drawable.report_expense_bar_background);
        bar.addView(expenseSegment, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                (float) (expenses / total)));
        return bar;
    }

    private String formatRange(long startMillis, long endInclusiveMillis) {
        DateFormat formatter = DateFormat.getDateInstance(DateFormat.MEDIUM);
        return formatter.format(new Date(startMillis))
                + " - "
                + formatter.format(new Date(endInclusiveMillis));
    }

    private void setFiltersEnabled(boolean enabled) {
        weekFilter.setEnabled(enabled);
        monthFilter.setEnabled(enabled);
        yearFilter.setEnabled(enabled);
        customFilter.setEnabled(enabled);
    }

    private void setSelectedFilter(MaterialButton selected) {
        int selectedTint = getColor(R.color.ui_e8ddbb);
        int defaultTint = getColor(R.color.ui_ffffff);
        int selectedTextColor = getColor(R.color.ui_704900);
        int defaultTextColor = getColor(R.color.ui_77716a);
        int selectedStroke = getColor(R.color.ui_9a6e00);
        int defaultStroke = getColor(R.color.ui_e7ddc8);
        styleFilter(weekFilter, selected, selectedTint, defaultTint,
                selectedTextColor, defaultTextColor, selectedStroke, defaultStroke);
        styleFilter(monthFilter, selected, selectedTint, defaultTint,
                selectedTextColor, defaultTextColor, selectedStroke, defaultStroke);
        styleFilter(yearFilter, selected, selectedTint, defaultTint,
                selectedTextColor, defaultTextColor, selectedStroke, defaultStroke);
        styleFilter(customFilter, selected, selectedTint, defaultTint,
                selectedTextColor, defaultTextColor, selectedStroke, defaultStroke);
    }

    private void styleFilter(
            MaterialButton filter,
            MaterialButton selected,
            int selectedTint,
            int defaultTint,
            int selectedTextColor,
            int defaultTextColor,
            int selectedStroke,
            int defaultStroke) {
        boolean isSelected = filter == selected;
        filter.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                isSelected ? selectedTint : defaultTint));
        filter.setTextColor(isSelected ? selectedTextColor : defaultTextColor);
        filter.setStrokeColor(android.content.res.ColorStateList.valueOf(
                isSelected ? selectedStroke : defaultStroke));
    }

    private void removeCurrentObservers() {
        if (totalsSource != null && totalsObserver != null) {
            totalsSource.removeObserver(totalsObserver);
        }
        if (categorySource != null && categoryObserver != null) {
            categorySource.removeObserver(categoryObserver);
        }
        if (accountSource != null && accountObserver != null) {
            accountSource.removeObserver(accountObserver);
        }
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
        removeCurrentObservers();
        storageExecutor.shutdown();
        super.onDestroy();
    }
}
