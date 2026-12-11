package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import androidx.room.Transaction;

import java.util.List;

@Dao
public interface AccountDao {
    @Query("SELECT * FROM accounts WHERE is_archived = 0 ORDER BY account_name COLLATE NOCASE")
    LiveData<List<AccountEntity>> observeActiveAccounts();

    @Transaction
    @Query("SELECT a.*, a.opening_balance_pesewas + COALESCE(SUM(CASE " +
            "WHEN t.transaction_type IN ('INCOME', 'TRANSFER_IN') THEN t.amount_pesewas " +
            "WHEN t.transaction_type IN ('EXPENSE', 'TRANSFER_OUT') THEN -t.amount_pesewas " +
            "ELSE 0 END), 0) AS current_balance_pesewas " +
            "FROM accounts a LEFT JOIN transactions t ON t.account_id = a.id " +
            "WHERE a.is_archived = 0 GROUP BY a.id ORDER BY a.account_name COLLATE NOCASE")
    LiveData<List<AccountSummary>> observeActiveAccountSummaries();

    @Query("SELECT COALESCE(SUM(account_balance), 0) FROM (" +
            "SELECT a.opening_balance_pesewas + COALESCE(SUM(CASE " +
            "WHEN t.transaction_type IN ('INCOME', 'TRANSFER_IN') THEN t.amount_pesewas " +
            "WHEN t.transaction_type IN ('EXPENSE', 'TRANSFER_OUT') THEN -t.amount_pesewas " +
            "ELSE 0 END), 0) AS account_balance " +
            "FROM accounts a LEFT JOIN transactions t ON t.account_id = a.id " +
            "WHERE a.is_archived = 0 GROUP BY a.id)")
    LiveData<Long> observeActiveCurrentBalancePesewas();

    @Query("SELECT * FROM accounts WHERE id = :accountId AND is_archived = 0 LIMIT 1")
    AccountEntity findActiveById(long accountId);

    @Query("SELECT * FROM accounts WHERE is_archived = 0 ORDER BY account_name COLLATE NOCASE")
    List<AccountEntity> findAllActive();

    @Insert
    long insert(AccountEntity account);

    @Update
    int update(AccountEntity account);

    @Query("UPDATE accounts SET is_archived = 1 WHERE id = :accountId AND is_archived = 0")
    int archive(long accountId);
}
