package com.personal.expensetracker.data;

import androidx.room.ColumnInfo;

public class BudgetSummary {
    @ColumnInfo(name = "budget_id")
    public long budgetId;

    @ColumnInfo(name = "category_id")
    public long categoryId;

    @ColumnInfo(name = "category_name")
    public String categoryName;

    @ColumnInfo(name = "limit_pesewas")
    public long limitPesewas;

    @ColumnInfo(name = "spent_pesewas")
    public long spentPesewas;
}
