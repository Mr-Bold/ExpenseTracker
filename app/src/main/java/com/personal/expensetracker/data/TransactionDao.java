package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface TransactionDao {
    @Query("SELECT t.*, a.account_name AS account_name, c.category_name AS category_name, " +
            "related.account_name AS related_account_name " +
            "FROM transactions t " +
            "INNER JOIN accounts a ON a.id = t.account_id " +
            "LEFT JOIN categories c ON c.id = t.category_id " +
            "LEFT JOIN accounts related ON related.id = t.related_account_id " +
            "WHERE t.transaction_type != 'TRANSFER_IN' " +
            "AND (:filterType = 'ALL' OR t.transaction_type = :filterType) " +
            "ORDER BY t.transaction_date DESC, t.id DESC")
    LiveData<List<TransactionListItem>> observeByType(String filterType);

    @Query("SELECT * FROM (" +
            "SELECT 'TRANSACTION' AS activity_type, " +
            "CASE WHEN t.description IS NOT NULL AND TRIM(t.description) != '' " +
            "THEN t.description WHEN t.transaction_type = 'TRANSFER_OUT' " +
            "THEN 'Transfer' ELSE COALESCE(c.category_name, 'Transaction') END AS title, " +
            "CASE WHEN t.transaction_type = 'TRANSFER_OUT' " +
            "THEN a.account_name || ' to ' || COALESCE(related.account_name, '') " +
            "ELSE COALESCE(c.category_name, 'Transaction') || ' - ' || a.account_name " +
            "END AS detail, t.amount_pesewas AS amount_pesewas, " +
            "t.transaction_date AS activity_date, t.transaction_type AS transaction_type, " +
            "t.id AS id FROM transactions t " +
            "INNER JOIN accounts a ON a.id = t.account_id " +
            "LEFT JOIN categories c ON c.id = t.category_id " +
            "LEFT JOIN accounts related ON related.id = t.related_account_id " +
            "WHERE t.transaction_type != 'TRANSFER_IN' " +
            "UNION ALL " +
            "SELECT 'SAVINGS' AS activity_type, g.goal_name AS title, " +
            "CASE WHEN c.note IS NULL OR TRIM(c.note) = '' " +
            "THEN 'Savings contribution' ELSE c.note END AS detail, " +
            "c.amount_pesewas AS amount_pesewas, c.contribution_date AS activity_date, " +
            "'SAVINGS' AS transaction_type, c.id AS id " +
            "FROM savings_contributions c INNER JOIN savings_goals g ON g.id = c.goal_id" +
            ") ORDER BY activity_date DESC, id DESC LIMIT 6")
    LiveData<List<RecentActivityItem>> observeRecentActivities();

    @Query("SELECT * FROM transactions WHERE id = :transactionId LIMIT 1")
    LiveData<TransactionEntity> observeById(long transactionId);

    @Query("SELECT * FROM transactions WHERE id = :transactionId LIMIT 1")
    TransactionEntity findById(long transactionId);

    @Query("SELECT * FROM transactions WHERE reference = :reference LIMIT 1")
    TransactionEntity findByReference(String reference);

    @Query("SELECT * FROM transactions WHERE transfer_group_id = :groupId")
    List<TransactionEntity> findTransferGroup(String groupId);

    @Insert
    long insert(TransactionEntity transaction);

    @Update
    int update(TransactionEntity transaction);

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    int deleteById(long transactionId);

    @Query("DELETE FROM transactions WHERE transfer_group_id = :groupId")
    int deleteTransferGroup(String groupId);
}
