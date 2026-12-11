package com.personal.expensetracker.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import androidx.lifecycle.LiveData;

import java.util.List;

@Dao
public interface SavingsDao {
    @Query("SELECT COALESCE(SUM(amount_pesewas), 0) FROM savings_contributions")
    LiveData<Long> observeTotalSavedPesewas();

    @Query("SELECT g.id AS id, g.goal_name AS goal_name, " +
            "g.target_pesewas AS target_pesewas, " +
            "COALESCE(SUM(c.amount_pesewas), 0) AS saved_pesewas " +
            "FROM savings_goals g LEFT JOIN savings_contributions c ON c.goal_id = g.id " +
            "GROUP BY g.id, g.goal_name, g.target_pesewas ORDER BY g.created_at DESC, g.id DESC")
    LiveData<List<SavingsGoalSummary>> observeGoals();

    @Query("SELECT * FROM savings_goals WHERE id = :goalId LIMIT 1")
    SavingsGoalEntity findGoalById(long goalId);

    @Query("SELECT * FROM savings_contributions WHERE goal_id = :goalId " +
            "ORDER BY contribution_date DESC, id DESC")
    LiveData<List<SavingsContributionEntity>> observeContributionsForGoal(long goalId);

    @Query("SELECT * FROM savings_contributions WHERE id = :contributionId LIMIT 1")
    SavingsContributionEntity findContributionById(long contributionId);

    @Insert
    long insertGoal(SavingsGoalEntity goal);

    @Update
    int updateGoal(SavingsGoalEntity goal);

    @Query("DELETE FROM savings_goals WHERE id = :goalId")
    int deleteGoal(long goalId);

    @Insert
    long insertContribution(SavingsContributionEntity contribution);

    @Query("DELETE FROM savings_contributions WHERE id = :contributionId AND goal_id = :goalId")
    int deleteContribution(long goalId, long contributionId);
}
