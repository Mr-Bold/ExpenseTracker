package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface BudgetDao {
    @Query("SELECT COALESCE(SUM(limit_pesewas), 0) FROM budgets")
    LiveData<Long> observeTotalWeeklyLimitsPesewas();

    @Query("SELECT b.id AS budget_id, b.category_id AS category_id, " +
            "c.category_name AS category_name, b.limit_pesewas AS limit_pesewas, " +
            "COALESCE(SUM(t.amount_pesewas), 0) AS spent_pesewas " +
            "FROM budgets b INNER JOIN categories c ON c.id = b.category_id " +
            "LEFT JOIN transactions t ON t.category_id = b.category_id " +
            "AND t.transaction_type = 'EXPENSE' AND t.status = 'COMPLETED' " +
            "AND t.transaction_date >= :weekStart AND t.transaction_date < :weekEnd " +
            "GROUP BY b.id, b.category_id, c.category_name, b.limit_pesewas " +
            "ORDER BY c.category_name COLLATE NOCASE")
    LiveData<List<BudgetSummary>> observeWeekSummaries(long weekStart, long weekEnd);

    @Query("SELECT * FROM budgets WHERE id = :budgetId LIMIT 1")
    BudgetEntity findById(long budgetId);

    @Query("SELECT * FROM budgets WHERE category_id = :categoryId LIMIT 1")
    BudgetEntity findByCategoryId(long categoryId);

    @Insert
    long insert(BudgetEntity budget);

    @Update
    int update(BudgetEntity budget);

    @Query("DELETE FROM budgets WHERE id = :budgetId")
    int deleteById(long budgetId);
}
