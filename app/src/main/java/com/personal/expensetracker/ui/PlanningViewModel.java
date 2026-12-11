package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.personal.expensetracker.data.BudgetEntity;
import com.personal.expensetracker.data.BudgetSummary;
import com.personal.expensetracker.data.CategoryEntity;
import com.personal.expensetracker.data.PlanningRepository;
import com.personal.expensetracker.data.SavingsContributionEntity;
import com.personal.expensetracker.data.SavingsGoalEntity;
import com.personal.expensetracker.data.SavingsGoalSummary;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PlanningViewModel extends ViewModel {
    private static final String TAG = "PlanningViewModel";

    private final PlanningRepository repository;
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<OperationResult> operationResult = new MutableLiveData<>();

    public PlanningViewModel(PlanningRepository repository) {
        this.repository = repository;
    }

    public LiveData<List<CategoryEntity>> observeExpenseCategories() {
        return repository.observeExpenseCategories();
    }

    public LiveData<List<BudgetSummary>> observeWeekBudgets(long start, long end) {
        return repository.observeWeekBudgets(start, end);
    }

    public LiveData<List<SavingsGoalSummary>> observeSavingsGoals() {
        return repository.observeSavingsGoals();
    }

    public LiveData<List<SavingsContributionEntity>> observeSavingsContributions(long goalId) {
        return repository.observeSavingsContributions(goalId);
    }

    public LiveData<OperationResult> getOperationResult() {
        return operationResult;
    }

    public void saveBudget(BudgetEntity budget) {
        execute(OperationType.BUDGET_SAVED, () -> repository.saveBudget(budget));
    }

    public void deleteBudget(long budgetId) {
        execute(OperationType.BUDGET_DELETED, () -> repository.deleteBudget(budgetId));
    }

    public void saveGoal(SavingsGoalEntity goal) {
        execute(OperationType.GOAL_SAVED, () -> repository.saveGoal(goal));
    }

    public void addContribution(SavingsContributionEntity contribution) {
        execute(OperationType.CONTRIBUTION_ADDED, () -> repository.addContribution(contribution));
    }

    public void deleteContribution(long goalId, long contributionId) {
        execute(
                OperationType.CONTRIBUTION_DELETED,
                () -> repository.deleteContribution(goalId, contributionId));
    }

    public void deleteGoal(long goalId) {
        execute(OperationType.GOAL_DELETED, () -> repository.deleteGoal(goalId));
    }

    private void execute(OperationType type, Runnable operation) {
        databaseExecutor.execute(() -> {
            try {
                operation.run();
                operationResult.postValue(OperationResult.success(type));
            } catch (IllegalArgumentException exception) {
                operationResult.postValue(OperationResult.failure(type, exception.getMessage()));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "A planning operation failed.", exception);
                operationResult.postValue(OperationResult.failure(type, null));
            }
        });
    }

    @Override
    protected void onCleared() {
        databaseExecutor.shutdown();
    }

    public enum OperationType {
        BUDGET_SAVED,
        BUDGET_DELETED,
        GOAL_SAVED,
        GOAL_DELETED,
        CONTRIBUTION_ADDED,
        CONTRIBUTION_DELETED
    }

    public static final class OperationResult {
        public final boolean successful;
        public final OperationType operationType;
        public final String errorMessage;

        private OperationResult(
                boolean successful,
                OperationType operationType,
                String errorMessage) {
            this.successful = successful;
            this.operationType = operationType;
            this.errorMessage = errorMessage;
        }

        private static OperationResult success(OperationType type) {
            return new OperationResult(true, type, null);
        }

        private static OperationResult failure(OperationType type, String errorMessage) {
            return new OperationResult(false, type, errorMessage);
        }
    }
}
