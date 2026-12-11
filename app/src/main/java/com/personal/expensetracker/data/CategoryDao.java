package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CategoryDao {
    @Query("SELECT * FROM categories WHERE category_type = :type ORDER BY category_name COLLATE NOCASE")
    LiveData<List<CategoryEntity>> observeByType(String type);

    @Query("SELECT * FROM categories WHERE id = :categoryId LIMIT 1")
    CategoryEntity findById(long categoryId);

    @Query("SELECT * FROM categories ORDER BY category_name COLLATE NOCASE")
    List<CategoryEntity> findAll();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(CategoryEntity category);
}
