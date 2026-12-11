package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "sms_senders",
        indices = @Index(value = "normalized_sender", unique = true))
public class SmsSenderEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "sender_address")
    public String senderAddress;

    @NonNull
    @ColumnInfo(name = "normalized_sender")
    public String normalizedSender;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    public SmsSenderEntity(
            @NonNull String senderAddress,
            @NonNull String normalizedSender,
            long createdAt) {
        this.senderAddress = senderAddress;
        this.normalizedSender = normalizedSender;
        this.createdAt = createdAt;
    }
}
