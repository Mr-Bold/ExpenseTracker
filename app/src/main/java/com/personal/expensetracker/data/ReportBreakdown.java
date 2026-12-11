package com.personal.expensetracker.data;

import androidx.room.ColumnInfo;

public class ReportBreakdown {
    @ColumnInfo(name = "label")
    public String label;

    @ColumnInfo(name = "income_pesewas")
    public long incomePesewas;

    @ColumnInfo(name = "expense_pesewas")
    public long expensePesewas;

    @ColumnInfo(name = "transaction_count")
    public long transactionCount;
}
