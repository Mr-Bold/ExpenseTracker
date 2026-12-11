package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.PlanningRepository;
import com.personal.expensetracker.data.SavingsContributionEntity;
import com.personal.expensetracker.data.SavingsGoalEntity;
import com.personal.expensetracker.data.SavingsGoalSummary;
import com.personal.expensetracker.ui.PlanningViewModel.OperationType;
import com.personal.expensetracker.util.Money;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SavingsActivity extends SecureActivity {
    private static final String TAG = "SavingsActivity";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private PlanningViewModel viewModel;
    private LinearLayout savingsList;
    private TextView emptyState;
    private TextView errorView;
    private MaterialButton addGoalButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_savings);

        savingsList = findViewById(R.id.savings_list);
        emptyState = findViewById(R.id.savings_empty);
        errorView = findViewById(R.id.savings_error);
        addGoalButton = findViewById(R.id.add_goal_button);
        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.savings_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        addGoalButton.setEnabled(false);
        addGoalButton.setOnClickListener(view -> showGoalDialog(null));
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
                    addGoalButton.setEnabled(true);
                    viewModel.observeSavingsGoals().observe(this, this::renderGoals);
                    observeOperations();
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Savings storage could not be initialized.", exception);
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
            int message;
            if (result.operationType == OperationType.CONTRIBUTION_ADDED) {
                message = R.string.savings_contribution_added;
            } else if (result.operationType == OperationType.CONTRIBUTION_DELETED) {
                message = R.string.savings_contribution_deleted;
            } else if (result.operationType == OperationType.GOAL_DELETED) {
                message = R.string.savings_goal_deleted;
            } else {
                message = R.string.savings_goal_saved;
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        });
    }

    private void renderGoals(List<SavingsGoalSummary> goals) {
        savingsList.removeAllViews();
        emptyState.setVisibility(goals.isEmpty() ? View.VISIBLE : View.GONE);
        for (SavingsGoalSummary goal : goals) {
            savingsList.addView(createGoalCard(goal));
        }
    }

    private MaterialCardView createGoalCard(SavingsGoalSummary goal) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(15), dp(12), dp(15), dp(12));
        card.addView(content);

        TextView name = new TextView(this);
        name.setText(goal.goalName);
        name.setTextColor(getColor(R.color.ui_222222));
        name.setTextSize(16);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(name);

        TextView totals = new TextView(this);
        totals.setText(getString(
                R.string.savings_progress_format,
                Money.formatCedis(goal.savedPesewas),
                Money.formatCedis(goal.targetPesewas)));
        totals.setTextColor(getColor(R.color.ui_555555));
        totals.setTextSize(16);
        LinearLayout.LayoutParams totalsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        totalsParams.topMargin = dp(6);
        content.addView(totals, totalsParams);

        ProgressBar progress = new ProgressBar(
                this,
                null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(progressPercent(goal.savedPesewas, goal.targetPesewas));
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.ui_9a6e00)));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(8));
        progressParams.topMargin = dp(8);
        content.addView(progress, progressParams);

        LinearLayout contributionActions = new LinearLayout(this);
        contributionActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams contributionActionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        contributionActionsParams.topMargin = dp(8);
        content.addView(contributionActions, contributionActionsParams);

        MaterialButton contribute = createActionButton(
                R.string.savings_contribute,
                getColor(R.color.ui_ffffff));
        contribute.setOnClickListener(view -> showContributionDialog(goal.id));
        contributionActions.addView(contribute, weightedButtonParams());

        MaterialButton history = createActionButton(
                R.string.savings_history,
                getColor(R.color.ui_ffffff));
        history.setOnClickListener(view -> showContributionHistory(goal));
        LinearLayout.LayoutParams historyParams = weightedButtonParams();
        historyParams.leftMargin = dp(6);
        contributionActions.addView(history, historyParams);

        LinearLayout goalActions = new LinearLayout(this);
        goalActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams goalActionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        goalActionsParams.topMargin = dp(6);
        content.addView(goalActions, goalActionsParams);

        MaterialButton edit = createActionButton(
                R.string.budget_edit,
                getColor(R.color.ui_ffffff));
        edit.setOnClickListener(view -> showGoalDialog(goal));
        goalActions.addView(edit, weightedButtonParams());

        MaterialButton delete = createActionButton(
                R.string.budget_delete,
                getColor(R.color.ui_f2e5e3));
        delete.setOnClickListener(view -> confirmDelete(goal));
        LinearLayout.LayoutParams deleteParams = weightedButtonParams();
        deleteParams.leftMargin = dp(6);
        goalActions.addView(delete, deleteParams);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);
        return card;
    }

    private void showContributionHistory(SavingsGoalSummary goal) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(4), dp(20), 0);

        TextView total = new TextView(this);
        total.setText(getString(
                R.string.savings_progress_format,
                Money.formatCedis(goal.savedPesewas),
                Money.formatCedis(goal.targetPesewas)));
        total.setTextColor(getColor(R.color.ui_555555));
        total.setTextSize(16);
        content.addView(total);

        LinearLayout contributionList = new LinearLayout(this);
        contributionList.setOrientation(LinearLayout.VERTICAL);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(contributionList);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(300));
        scrollParams.topMargin = dp(10);
        content.addView(scrollView, scrollParams);

        LiveData<List<SavingsContributionEntity>> contributions =
                viewModel.observeSavingsContributions(goal.id);
        Observer<List<SavingsContributionEntity>> observer =
                rows -> renderContributions(contributionList, goal.id, rows);
        LiveData<List<SavingsGoalSummary>> goals = viewModel.observeSavingsGoals();
        Observer<List<SavingsGoalSummary>> goalObserver = rows -> {
            for (SavingsGoalSummary updatedGoal : rows) {
                if (updatedGoal.id == goal.id) {
                    total.setText(getString(
                            R.string.savings_progress_format,
                            Money.formatCedis(updatedGoal.savedPesewas),
                            Money.formatCedis(updatedGoal.targetPesewas)));
                    return;
                }
            }
        };
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.savings_history_title, goal.goalName))
                .setView(content)
                .setPositiveButton(R.string.account_cancel, null)
                .create();
        dialog.setOnDismissListener(ignored -> {
            contributions.removeObserver(observer);
            goals.removeObserver(goalObserver);
        });
        dialog.show();
        contributions.observe(this, observer);
        goals.observe(this, goalObserver);
    }

    private void renderContributions(
            LinearLayout contributionList,
            long goalId,
            List<SavingsContributionEntity> contributions) {
        contributionList.removeAllViews();
        if (contributions.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.savings_history_empty);
            empty.setTextColor(getColor(R.color.ui_666666));
            empty.setGravity(android.view.Gravity.CENTER);
            empty.setPadding(dp(12), dp(24), dp(12), dp(24));
            contributionList.addView(empty);
            return;
        }

        for (SavingsContributionEntity contribution : contributions) {
            contributionList.addView(createContributionCard(goalId, contribution));
        }
    }

    private MaterialCardView createContributionCard(
            long goalId,
            SavingsContributionEntity contribution) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(10));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(10), dp(8), dp(8), dp(8));
        card.addView(row);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        row.addView(details, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1));

        TextView amountAndDate = new TextView(this);
        String date = DateFormat.getDateFormat(this)
                .format(new Date(contribution.contributionDate));
        amountAndDate.setText(getString(
                R.string.savings_history_entry,
                Money.formatCedis(contribution.amountPesewas),
                date));
        amountAndDate.setTextColor(getColor(R.color.ui_222222));
        amountAndDate.setTextSize(16);
        amountAndDate.setTypeface(null, android.graphics.Typeface.BOLD);
        details.addView(amountAndDate);

        if (contribution.note != null && !contribution.note.trim().isEmpty()) {
            TextView note = new TextView(this);
            note.setText(getString(R.string.savings_history_note, contribution.note));
            note.setTextColor(getColor(R.color.ui_666666));
            note.setTextSize(16);
            details.addView(note);
        }

        MaterialButton delete = createActionButton(
                R.string.transaction_delete,
                getColor(R.color.ui_f2e5e3));
        delete.setOnClickListener(view ->
                confirmDeleteContribution(goalId, contribution));
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        deleteParams.leftMargin = dp(6);
        row.addView(delete, deleteParams);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(8);
        card.setLayoutParams(cardParams);
        return card;
    }

    private void confirmDeleteContribution(
            long goalId,
            SavingsContributionEntity contribution) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.savings_contribution_delete_title)
                .setMessage(getString(
                        R.string.savings_contribution_delete_message,
                        Money.formatCedis(contribution.amountPesewas)))
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.transaction_delete, (dialog, which) ->
                        viewModel.deleteContribution(goalId, contribution.id))
                .show();
    }

    private void showGoalDialog(@Nullable SavingsGoalSummary existing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), 0);

        EditText nameInput = new EditText(this);
        nameInput.setHint(R.string.savings_goal_name_hint);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        nameInput.setSingleLine(true);
        if (existing != null) {
            nameInput.setText(existing.goalName);
        }
        form.addView(nameInput);

        EditText targetInput = new EditText(this);
        targetInput.setHint(R.string.savings_target_hint);
        targetInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        targetInput.setSingleLine(true);
        if (existing != null) {
            targetInput.setText(Money.formatAmount(existing.targetPesewas));
        }
        LinearLayout.LayoutParams targetParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        targetParams.topMargin = dp(8);
        form.addView(targetInput, targetParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null
                        ? R.string.savings_add_goal
                        : R.string.savings_edit_goal)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        nameInput.setError(getString(R.string.savings_goal_name_required));
                        return;
                    }

                    long targetPesewas;
                    try {
                        targetPesewas = Money.parsePesewas(
                                targetInput.getText().toString());
                    } catch (IllegalArgumentException exception) {
                        targetInput.setError(exception.getMessage());
                        return;
                    }
                    if (targetPesewas <= 0) {
                        targetInput.setError(getString(R.string.savings_target_required));
                        return;
                    }

                    SavingsGoalEntity goal = new SavingsGoalEntity(
                            name,
                            targetPesewas,
                            0,
                            System.currentTimeMillis());
                    if (existing != null) {
                        goal.id = existing.id;
                    }
                    viewModel.saveGoal(goal);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void showContributionDialog(long goalId) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), 0);

        EditText amountInput = new EditText(this);
        amountInput.setHint(R.string.savings_contribution_amount_hint);
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setSingleLine(true);
        form.addView(amountInput);

        EditText noteInput = new EditText(this);
        noteInput.setHint(R.string.savings_contribution_note_hint);
        noteInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        noteInput.setSingleLine(true);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = dp(8);
        form.addView(noteInput, noteParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.savings_contribute)
                .setMessage(R.string.savings_tracking_disclaimer)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    long amountPesewas;
                    try {
                        amountPesewas = Money.parsePesewas(
                                amountInput.getText().toString());
                    } catch (IllegalArgumentException exception) {
                        amountInput.setError(exception.getMessage());
                        return;
                    }
                    if (amountPesewas <= 0) {
                        amountInput.setError(getString(
                                R.string.savings_contribution_amount_required));
                        return;
                    }
                    String note = noteInput.getText().toString().trim();
                    viewModel.addContribution(new SavingsContributionEntity(
                            goalId,
                            amountPesewas,
                            note.isEmpty() ? null : note,
                            System.currentTimeMillis(),
                            System.currentTimeMillis()));
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void confirmDelete(SavingsGoalSummary goal) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.savings_delete_title)
                .setMessage(getString(R.string.savings_delete_message, goal.goalName))
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.budget_delete, (dialog, which) ->
                        viewModel.deleteGoal(goal.id))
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

    private int progressPercent(long saved, long target) {
        if (target <= 0 || saved <= 0) {
            return 0;
        }
        return (int) Math.min(100d, (double) saved * 100d / (double) target);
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
