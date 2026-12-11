package com.personal.expensetracker.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "budgets",
        foreignKeys = @ForeignKey(
                entity = CategoryEntity.class,
                parentColumns = "id",
                childColumns = "category_id",
                onDelete = ForeignKey.CASCADE),
        indices = @Index(value = "category_id", unique = true))
public class BudgetEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "category_id")
    public long categoryId;

    @ColumnInfo(name = "limit_pesewas")
    public long limitPesewas;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public BudgetEntity(long categoryId, long limitPesewas, long createdAt, long updatedAt) {
        this.categoryId = categoryId;
        this.limitPesewas = limitPesewas;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
