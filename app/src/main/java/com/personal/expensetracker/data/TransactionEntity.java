package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "transactions",
        foreignKeys = {
                @ForeignKey(
                        entity = AccountEntity.class,
                        parentColumns = "id",
                        childColumns = "account_id",
                        onDelete = ForeignKey.RESTRICT),
                @ForeignKey(
                        entity = CategoryEntity.class,
                        parentColumns = "id",
                        childColumns = "category_id",
                        onDelete = ForeignKey.SET_NULL),
                @ForeignKey(
                        entity = AccountEntity.class,
                        parentColumns = "id",
                        childColumns = "related_account_id",
                        onDelete = ForeignKey.RESTRICT),
                @ForeignKey(
                        entity = TransactionEntity.class,
                        parentColumns = "id",
                        childColumns = "reversed_transaction_id",
                        onDelete = ForeignKey.SET_NULL)
        },
        indices = {
                @Index("account_id"),
                @Index("category_id"),
                @Index("related_account_id"),
                @Index("transfer_group_id"),
                @Index("transaction_date"),
                @Index("reversed_transaction_id")
        })
public class TransactionEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "account_id")
    public long accountId;

    @Nullable
    @ColumnInfo(name = "category_id")
    public Long categoryId;

    @NonNull
    @ColumnInfo(name = "transaction_type")
    public String transactionType;

    @ColumnInfo(name = "amount_pesewas")
    public long amountPesewas;

    @Nullable
    public String description;

    @ColumnInfo(name = "transaction_date")
    public long transactionDate;

    @Nullable
    public String reference;

    @NonNull
    public String source;

    @Nullable
    @ColumnInfo(name = "transfer_group_id")
    public String transferGroupId;

    @Nullable
    @ColumnInfo(name = "related_account_id")
    public Long relatedAccountId;

    @Nullable
    @ColumnInfo(name = "reversed_transaction_id")
    public Long reversedTransactionId;

    @NonNull
    public String status;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public TransactionEntity(
            long accountId,
            @Nullable Long categoryId,
            @NonNull String transactionType,
            long amountPesewas,
            @Nullable String description,
            long transactionDate,
            @Nullable String reference,
            @NonNull String source,
            @Nullable String transferGroupId,
            @Nullable Long relatedAccountId,
            @Nullable Long reversedTransactionId,
            @NonNull String status,
            long createdAt,
            long updatedAt) {
        this.accountId = accountId;
        this.categoryId = categoryId;
        this.transactionType = transactionType;
        this.amountPesewas = amountPesewas;
        this.description = description;
        this.transactionDate = transactionDate;
        this.reference = reference;
        this.source = source;
        this.transferGroupId = transferGroupId;
        this.relatedAccountId = relatedAccountId;
        this.reversedTransactionId = reversedTransactionId;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
