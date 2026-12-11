package com.personal.expensetracker.data;

import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Embedded;

public final class TransactionListItem {
    @Embedded
    public TransactionEntity transaction;

    @Nullable
    @ColumnInfo(name = "account_name")
    public String accountName;

    @Nullable
    @ColumnInfo(name = "category_name")
    public String categoryName;

    @Nullable
    @ColumnInfo(name = "related_account_name")
    public String relatedAccountName;
}
