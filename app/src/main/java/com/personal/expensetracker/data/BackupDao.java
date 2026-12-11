package com.personal.expensetracker.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface BackupDao {
    @Query("SELECT * FROM accounts ORDER BY id")
    List<AccountEntity> getAccounts();

    @Query("SELECT * FROM categories ORDER BY id")
    List<CategoryEntity> getCategories();

    @Query("SELECT * FROM transactions ORDER BY id")
    List<TransactionEntity> getTransactions();

    @Query("SELECT * FROM budgets ORDER BY id")
    List<BudgetEntity> getBudgets();

    @Query("SELECT * FROM savings_goals ORDER BY id")
    List<SavingsGoalEntity> getSavingsGoals();

    @Query("SELECT * FROM savings_contributions ORDER BY id")
    List<SavingsContributionEntity> getSavingsContributions();

    @Query("SELECT * FROM sms_senders ORDER BY id")
    List<SmsSenderEntity> getSmsSenders();

    @Query("DELETE FROM sms_candidates")
    void deleteSmsCandidates();

    @Query("DELETE FROM sms_senders")
    void deleteSmsSenders();

    @Query("DELETE FROM savings_contributions")
    void deleteSavingsContributions();

    @Query("DELETE FROM transactions")
    void deleteTransactions();

    @Query("DELETE FROM budgets")
    void deleteBudgets();

    @Query("DELETE FROM savings_goals")
    void deleteSavingsGoals();

    @Query("DELETE FROM accounts")
    void deleteAccounts();

    @Query("DELETE FROM categories")
    void deleteCategories();

    @Insert
    long[] insertAccounts(List<AccountEntity> accounts);

    @Insert
    long[] insertCategories(List<CategoryEntity> categories);

    @Insert
    long[] insertTransactions(List<TransactionEntity> transactions);

    @Insert
    long[] insertBudgets(List<BudgetEntity> budgets);

    @Insert
    long[] insertSavingsGoals(List<SavingsGoalEntity> goals);

    @Insert
    long[] insertSavingsContributions(List<SavingsContributionEntity> contributions);

    @Insert
    long[] insertSmsSenders(List<SmsSenderEntity> senders);

    @Query("UPDATE transactions SET reversed_transaction_id = :reversedId WHERE id = :id")
    int setReversedTransactionId(long id, long reversedId);
}
