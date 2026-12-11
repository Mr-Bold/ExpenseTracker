package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "accounts")
public class AccountEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "account_name")
    public String accountName;

    @NonNull
    @ColumnInfo(name = "account_type")
    public String accountType;

    @Nullable
    public String provider;

    @ColumnInfo(name = "opening_balance_pesewas")
    public long openingBalancePesewas;

    @NonNull
    public String currency;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "is_archived")
    public boolean archived;

    public AccountEntity(
            @NonNull String accountName,
            @NonNull String accountType,
            @Nullable String provider,
            long openingBalancePesewas,
            @NonNull String currency,
            long createdAt,
            boolean archived) {
        this.accountName = accountName;
        this.accountType = accountType;
        this.provider = provider;
        this.openingBalancePesewas = openingBalancePesewas;
        this.currency = currency;
        this.createdAt = createdAt;
        this.archived = archived;
    }
}
