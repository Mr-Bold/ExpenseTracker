package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ReportDao {
    @Query("SELECT " +
            "COALESCE(SUM(CASE WHEN transaction_type = 'INCOME' " +
            "THEN amount_pesewas ELSE 0 END), 0) AS income_pesewas, " +
            "COALESCE(SUM(CASE WHEN transaction_type = 'EXPENSE' " +
            "THEN amount_pesewas ELSE 0 END), 0) AS expense_pesewas, " +
            "COUNT(*) AS transaction_count " +
            "FROM transactions " +
            "WHERE transaction_type IN ('INCOME', 'EXPENSE') " +
            "AND status = 'COMPLETED' " +
            "AND transaction_date >= :startMillis AND transaction_date < :endMillis")
    LiveData<ReportTotals> observeTotals(long startMillis, long endMillis);

    @Query("SELECT COALESCE(c.category_name, 'Uncategorized') AS label, " +
            "COALESCE(SUM(CASE WHEN t.transaction_type = 'INCOME' " +
            "THEN t.amount_pesewas ELSE 0 END), 0) AS income_pesewas, " +
            "COALESCE(SUM(CASE WHEN t.transaction_type = 'EXPENSE' " +
            "THEN t.amount_pesewas ELSE 0 END), 0) AS expense_pesewas, " +
            "COUNT(*) AS transaction_count " +
            "FROM transactions t LEFT JOIN categories c ON c.id = t.category_id " +
            "WHERE t.transaction_type IN ('INCOME', 'EXPENSE') " +
            "AND t.status = 'COMPLETED' " +
            "AND t.transaction_date >= :startMillis AND t.transaction_date < :endMillis " +
            "GROUP BY c.id, c.category_name " +
            "ORDER BY expense_pesewas DESC, income_pesewas DESC, label COLLATE NOCASE")
    LiveData<List<ReportBreakdown>> observeByCategory(long startMillis, long endMillis);

    @Query("SELECT a.account_name AS label, " +
            "COALESCE(SUM(CASE WHEN t.transaction_type = 'INCOME' " +
            "THEN t.amount_pesewas ELSE 0 END), 0) AS income_pesewas, " +
            "COALESCE(SUM(CASE WHEN t.transaction_type = 'EXPENSE' " +
            "THEN t.amount_pesewas ELSE 0 END), 0) AS expense_pesewas, " +
            "COUNT(*) AS transaction_count " +
            "FROM transactions t INNER JOIN accounts a ON a.id = t.account_id " +
            "WHERE t.transaction_type IN ('INCOME', 'EXPENSE') " +
            "AND t.status = 'COMPLETED' " +
            "AND t.transaction_date >= :startMillis AND t.transaction_date < :endMillis " +
            "GROUP BY a.id, a.account_name " +
            "ORDER BY expense_pesewas DESC, income_pesewas DESC, label COLLATE NOCASE")
    LiveData<List<ReportBreakdown>> observeByAccount(long startMillis, long endMillis);
}
