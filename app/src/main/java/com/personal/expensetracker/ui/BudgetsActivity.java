package com.personal.expensetracker.ui;

import android.content.Intent;
import android.database.SQLException;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.BudgetEntity;
import com.personal.expensetracker.data.BudgetSummary;
import com.personal.expensetracker.data.CategoryEntity;
import com.personal.expensetracker.data.PlanningRepository;
import com.personal.expensetracker.ui.PlanningViewModel.OperationType;
import com.personal.expensetracker.util.Money;
import com.personal.expensetracker.util.WeekPeriod;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BudgetsActivity extends SecureActivity {
    private static final String TAG = "BudgetsActivity";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private PlanningViewModel viewModel;
    private LinearLayout budgetList;
    private TextView emptyState;
    private TextView errorView;
    private MaterialButton addBudgetButton;
    private List<CategoryEntity> categories = new ArrayList<>();
    private long weekStart;
    private long weekEnd;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budgets);

        budgetList = findViewById(R.id.budget_list);
        emptyState = findViewById(R.id.budget_empty);
        errorView = findViewById(R.id.budget_error);
        addBudgetButton = findViewById(R.id.add_budget_button);
        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.budget_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        addBudgetButton.setEnabled(false);
        addBudgetButton.setOnClickListener(view -> showBudgetDialog(null));

        WeekPeriod week = WeekPeriod.containing(
                System.currentTimeMillis(),
                Locale.getDefault(),
                TimeZone.getDefault());
        weekStart = week.getStartMillis();
        weekEnd = week.getEndMillis();
        String period = DateFormat.getDateInstance(DateFormat.MEDIUM)
                .format(new Date(weekStart))
                + " - "
                + DateFormat.getDateInstance(DateFormat.MEDIUM)
                .format(new Date(weekEnd - 1));
        ((TextView) findViewById(R.id.budget_week_period))
                .setText(getString(R.string.budget_week_range, period));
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
                    PlanningViewModelFactory factory = new PlanningViewModelFactory(
                            new PlanningRepository(database));
                    viewModel = new ViewModelProvider(this, factory)
                            .get(PlanningViewModel.class);
                    addBudgetButton.setEnabled(true);
                    viewModel.observeExpenseCategories().observe(this, this::updateCategories);
                    viewModel.observeWeekBudgets(weekStart, weekEnd)
                            .observe(this, this::renderBudgets);
                    observeOperations();
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Budget storage could not be initialized.", exception);
                new Handler(Looper.getMainLooper()).post(() -> showError(
                        getString(R.string.planning_storage_error)));
            }
        });
    }

    private void observeOperations() {
        viewModel.getOperationResult().observe(this, result -> {
            if (result == null) {
                return;
            }
            if (!result.successful) {
                showError(result.errorMessage == null
                        ? getString(R.string.planning_operation_error)
                        : result.errorMessage);
                return;
            }
            clearError();
            int message = result.operationType == OperationType.BUDGET_DELETED
                    ? R.string.budget_deleted
                    : R.string.budget_saved;
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        });
    }

    private void updateCategories(List<CategoryEntity> updatedCategories) {
        categories = new ArrayList<>(updatedCategories);
    }

    private void renderBudgets(List<BudgetSummary> budgets) {
        budgetList.removeAllViews();
        emptyState.setVisibility(budgets.isEmpty() ? View.VISIBLE : View.GONE);
        for (BudgetSummary budget : budgets) {
            budgetList.addView(createBudgetCard(budget));
        }
    }

    private MaterialCardView createBudgetCard(BudgetSummary budget) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(15), dp(12), dp(15), dp(12));
        card.addView(content);

        TextView categoryName = new TextView(this);
        categoryName.setText(budget.categoryName);
        categoryName.setTextColor(getColor(R.color.ui_222222));
        categoryName.setTextSize(16);
        categoryName.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(categoryName);

        TextView amount = new TextView(this);
        amount.setText(getString(
                R.string.budget_spent_of_limit,
                Money.formatCedis(budget.spentPesewas),
                Money.formatCedis(budget.limitPesewas)));
        amount.setTextColor(budget.spentPesewas > budget.limitPesewas
                ? getColor(R.color.ui_b42b2b)
                : getColor(R.color.ui_555555));
        amount.setTextSize(16);
        LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        amountParams.topMargin = dp(6);
        content.addView(amount, amountParams);

        ProgressBar progress = new ProgressBar(
                this,
                null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(progressPercent(budget.spentPesewas, budget.limitPesewas));
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(
                budget.spentPesewas > budget.limitPesewas ? getColor(R.color.ui_b42b2b) : getColor(R.color.ui_9a6e00)));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(8));
        progressParams.topMargin = dp(8);
        content.addView(progress, progressParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(8);
        content.addView(actions, actionsParams);

        MaterialButton edit = createActionButton(
                R.string.budget_edit,
                getColor(R.color.ui_ffffff));
        edit.setOnClickListener(view -> showBudgetDialog(budget));
        actions.addView(edit, weightedButtonParams());

        MaterialButton delete = createActionButton(R.string.budget_delete, getColor(R.color.ui_f2e5e3));
        delete.setOnClickListener(view -> confirmDelete(budget));
        LinearLayout.LayoutParams deleteParams = weightedButtonParams();
        deleteParams.leftMargin = dp(8);
        actions.addView(delete, deleteParams);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);
        return card;
    }

    private void showBudgetDialog(@Nullable BudgetSummary existing) {
        if (categories.isEmpty()) {
            Toast.makeText(this, R.string.budget_no_categories, Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), 0);

        Spinner categorySpinner = new Spinner(this);
        List<String> categoryNames = new ArrayList<>();
        int selectedPosition = 0;
        for (int index = 0; index < categories.size(); index++) {
            CategoryEntity category = categories.get(index);
            categoryNames.add(category.categoryName);
            if (existing != null && category.id == existing.categoryId) {
                selectedPosition = index;
            }
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                categoryNames);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(adapter);
        categorySpinner.setSelection(selectedPosition);
        form.addView(categorySpinner);

        EditText amountInput = new EditText(this);
        amountInput.setHint(R.string.budget_amount_hint);
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setSingleLine(true);
        if (existing != null) {
            amountInput.setText(Money.formatAmount(existing.limitPesewas));
        }
        LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        amountParams.topMargin = dp(10);
        form.addView(amountInput, amountParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? R.string.budget_add : R.string.budget_edit)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    long limitPesewas;
                    try {
                        limitPesewas = Money.parsePesewas(
                                amountInput.getText().toString());
                    } catch (IllegalArgumentException exception) {
                        amountInput.setError(exception.getMessage());
                        return;
                    }
                    if (limitPesewas <= 0) {
                        amountInput.setError(getString(R.string.budget_amount_required));
                        return;
                    }
                    CategoryEntity category = categories.get(
                            categorySpinner.getSelectedItemPosition());
                    BudgetEntity budget = new BudgetEntity(
                            category.id,
                            limitPesewas,
                            0,
                            System.currentTimeMillis());
                    if (existing != null) {
                        budget.id = existing.budgetId;
                    }
                    viewModel.saveBudget(budget);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void confirmDelete(BudgetSummary budget) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.budget_delete_title)
                .setMessage(getString(R.string.budget_delete_message, budget.categoryName))
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.budget_delete, (dialog, which) ->
                        viewModel.deleteBudget(budget.budgetId))
                .show();
    }

    private MaterialButton createActionButton(int textResource, int tint) {
        MaterialButton button = new MaterialButton(this);
        button.setText(textResource);
        button.setTextColor(getColor(R.color.ui_4a3a1a));
        button.setTextSize(16);
        button.setMinHeight(dp(38));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setCornerRadius(dp(10));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(tint));
        if (tint == getColor(R.color.ui_ffffff)) {
            button.setStrokeWidth(dp(1));
            button.setStrokeColor(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.ui_9a6e00)));
        }
        return button;
    }

    private LinearLayout.LayoutParams weightedButtonParams() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private int progressPercent(long spent, long limit) {
        if (limit <= 0 || spent <= 0) {
            return 0;
        }
        return (int) Math.min(100d, (double) spent * 100d / (double) limit);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    private void clearError() {
        errorView.setText("");
        errorView.setVisibility(View.GONE);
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
