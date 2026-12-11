package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "savings_goals")
public class SavingsGoalEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "goal_name")
    public String goalName;

    @ColumnInfo(name = "target_pesewas")
    public long targetPesewas;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public SavingsGoalEntity(
            @NonNull String goalName,
            long targetPesewas,
            long createdAt,
            long updatedAt) {
        this.goalName = goalName;
        this.targetPesewas = targetPesewas;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
