package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "savings_contributions",
        foreignKeys = @ForeignKey(
                entity = SavingsGoalEntity.class,
                parentColumns = "id",
                childColumns = "goal_id",
                onDelete = ForeignKey.CASCADE),
        indices = {
                @Index("goal_id"),
                @Index("contribution_date")
        })
public class SavingsContributionEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "goal_id")
    public long goalId;

    @ColumnInfo(name = "amount_pesewas")
    public long amountPesewas;

    @Nullable
    public String note;

    @ColumnInfo(name = "contribution_date")
    public long contributionDate;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    public SavingsContributionEntity(
            long goalId,
            long amountPesewas,
            @Nullable String note,
            long contributionDate,
            long createdAt) {
        this.goalId = goalId;
        this.amountPesewas = amountPesewas;
        this.note = note;
        this.contributionDate = contributionDate;
        this.createdAt = createdAt;
    }
}
