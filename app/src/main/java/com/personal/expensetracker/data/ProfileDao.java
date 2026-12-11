package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    LiveData<UserProfileEntity> observeProfile();

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    UserProfileEntity getProfile();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(UserProfileEntity profile);

    @Query("DELETE FROM user_profile")
    void deleteProfile();
}
