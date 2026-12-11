package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;

public final class RecentActivityItem {
    @NonNull
    @ColumnInfo(name = "activity_type")
    public String activityType;

    @NonNull
    public String title;

    @NonNull
    public String detail;

    @ColumnInfo(name = "amount_pesewas")
    public long amountPesewas;

    @ColumnInfo(name = "activity_date")
    public long activityDate;

    @NonNull
    @ColumnInfo(name = "transaction_type")
    public String transactionType;

    public long id;
}
