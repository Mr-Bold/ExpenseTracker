package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "categories",
        indices = {@Index(value = {"category_type", "category_name"}, unique = true)})
public class CategoryEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "category_name")
    public String categoryName;

    @NonNull
    @ColumnInfo(name = "category_type")
    public String categoryType;

    @Nullable
    public String icon;

    @ColumnInfo(name = "is_default")
    public boolean isDefault;

    public CategoryEntity(
            @NonNull String categoryName,
            @NonNull String categoryType,
            @Nullable String icon,
            boolean isDefault) {
        this.categoryName = categoryName;
        this.categoryType = categoryType;
        this.icon = icon;
        this.isDefault = isDefault;
    }
}
