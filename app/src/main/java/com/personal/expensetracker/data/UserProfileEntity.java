package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "user_profile")
public class UserProfileEntity {
    @PrimaryKey
    public long id;

    @NonNull
    @ColumnInfo(name = "display_name")
    public String displayName;

    @NonNull
    @ColumnInfo(name = "phone_number")
    public String phoneNumber;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public UserProfileEntity(
            long id,
            @NonNull String displayName,
            @NonNull String phoneNumber,
            long updatedAt) {
        this.id = id;
        this.displayName = displayName;
        this.phoneNumber = phoneNumber;
        this.updatedAt = updatedAt;
    }
}
