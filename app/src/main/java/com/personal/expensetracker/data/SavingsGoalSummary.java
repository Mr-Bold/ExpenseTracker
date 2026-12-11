package com.personal.expensetracker.data;

import androidx.room.ColumnInfo;

public class SavingsGoalSummary {
    public long id;

    @ColumnInfo(name = "goal_name")
    public String goalName;

    @ColumnInfo(name = "target_pesewas")
    public long targetPesewas;

    @ColumnInfo(name = "saved_pesewas")
    public long savedPesewas;
}
