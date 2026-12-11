package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "sms_candidates",
        indices = @Index(value = "source_fingerprint", unique = true))
public class SmsCandidateEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "sender_address")
    public String senderAddress;

    @ColumnInfo(name = "amount_pesewas")
    public long amountPesewas;

    @NonNull
    @ColumnInfo(name = "suggested_type")
    public String suggestedType;

    @Nullable
    @ColumnInfo(name = "suggested_category")
    public String suggestedCategory;

    @ColumnInfo(name = "received_at")
    public long receivedAt;

    @NonNull
    @ColumnInfo(name = "source_fingerprint")
    public String sourceFingerprint;

    public SmsCandidateEntity(
            @NonNull String senderAddress,
            long amountPesewas,
            @NonNull String suggestedType,
            @Nullable String suggestedCategory,
            long receivedAt,
            @NonNull String sourceFingerprint) {
        this.senderAddress = senderAddress;
        this.amountPesewas = amountPesewas;
        this.suggestedType = suggestedType;
        this.suggestedCategory = suggestedCategory;
        this.receivedAt = receivedAt;
        this.sourceFingerprint = sourceFingerprint;
    }
}
