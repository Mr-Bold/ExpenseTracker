package com.personal.expensetracker.data;

import androidx.room.ColumnInfo;
import androidx.room.Embedded;

public final class AccountSummary {
    @Embedded
    public AccountEntity account;

    @ColumnInfo(name = "current_balance_pesewas")
    public long currentBalancePesewas;
}
