package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;

import java.util.List;

public final class PlanningRepository {
    private final BudgetDao budgetDao;
    private final CategoryDao categoryDao;
    private final SavingsDao savingsDao;

    public PlanningRepository(AppDatabase database) {
        budgetDao = database.budgetDao();
        categoryDao = database.categoryDao();
        savingsDao = database.savingsDao();
    }

    public LiveData<List<CategoryEntity>> observeExpenseCategories() {
        return categoryDao.observeByType(TransactionRepository.TYPE_EXPENSE);
    }

    public LiveData<List<BudgetSummary>> observeWeekBudgets(long weekStart, long weekEnd) {
        return budgetDao.observeWeekSummaries(weekStart, weekEnd);
    }

    public void saveBudget(BudgetEntity budget) {
        if (budget.limitPesewas <= 0) {
            throw new IllegalArgumentException("Enter a budget amount greater than zero.");
        }
        CategoryEntity category = categoryDao.findById(budget.categoryId);
        if (category == null
                || !TransactionRepository.TYPE_EXPENSE.equals(category.categoryType)) {
            throw new IllegalArgumentException("Choose an expense category.");
        }

        if (budget.id == 0) {
            if (budgetDao.findByCategoryId(budget.categoryId) != null) {
                throw new IllegalArgumentException(
                        "A weekly budget already exists for that category.");
            }
            budget.createdAt = System.currentTimeMillis();
            budget.updatedAt = budget.createdAt;
            budgetDao.insert(budget);
            return;
        }

        BudgetEntity existingBudget = budgetDao.findById(budget.id);
        if (existingBudget == null) {
            throw new IllegalStateException("The budget could not be updated.");
        }
        BudgetEntity existingForCategory = budgetDao.findByCategoryId(budget.categoryId);
        if (existingForCategory != null && existingForCategory.id != budget.id) {
            throw new IllegalArgumentException(
                    "A weekly budget already exists for that category.");
        }
        budget.createdAt = existingBudget.createdAt;
        budget.updatedAt = System.currentTimeMillis();
        if (budgetDao.update(budget) != 1) {
            throw new IllegalStateException("The budget could not be updated.");
        }
    }

    public void deleteBudget(long budgetId) {
        if (budgetDao.deleteById(budgetId) != 1) {
            throw new IllegalStateException("The budget no longer exists.");
        }
    }

    public LiveData<List<SavingsGoalSummary>> observeSavingsGoals() {
        return savingsDao.observeGoals();
    }

    public LiveData<List<SavingsContributionEntity>> observeSavingsContributions(long goalId) {
        return savingsDao.observeContributionsForGoal(goalId);
    }

    public void saveGoal(SavingsGoalEntity goal) {
        String normalizedName = goal.goalName.trim();
        if (normalizedName.isEmpty()) {
            throw new IllegalArgumentException("Enter a goal name.");
        }
        if (goal.targetPesewas <= 0) {
            throw new IllegalArgumentException("Enter a target greater than zero.");
        }
        goal.goalName = normalizedName;
        goal.updatedAt = System.currentTimeMillis();
        if (goal.id == 0) {
            goal.createdAt = goal.updatedAt;
            savingsDao.insertGoal(goal);
            return;
        }
        SavingsGoalEntity existingGoal = savingsDao.findGoalById(goal.id);
        if (existingGoal == null) {
            throw new IllegalStateException("The savings goal could not be updated.");
        }
        goal.createdAt = existingGoal.createdAt;
        if (savingsDao.updateGoal(goal) != 1) {
            throw new IllegalStateException("The savings goal could not be updated.");
        }
    }

    public void addContribution(SavingsContributionEntity contribution) {
        if (contribution.amountPesewas <= 0) {
            throw new IllegalArgumentException("Enter a contribution greater than zero.");
        }
        if (savingsDao.findGoalById(contribution.goalId) == null) {
            throw new IllegalStateException("The savings goal no longer exists.");
        }
        contribution.createdAt = System.currentTimeMillis();
        savingsDao.insertContribution(contribution);
    }

    public void deleteContribution(long goalId, long contributionId) {
        SavingsContributionEntity contribution =
                savingsDao.findContributionById(contributionId);
        if (contribution == null || contribution.goalId != goalId) {
            throw new IllegalStateException("The savings contribution no longer exists.");
        }
        if (savingsDao.deleteContribution(goalId, contributionId) != 1) {
            throw new IllegalStateException("The savings contribution could not be deleted.");
        }
    }

    public void deleteGoal(long goalId) {
        if (savingsDao.deleteGoal(goalId) != 1) {
            throw new IllegalStateException("The savings goal no longer exists.");
        }
    }
}
