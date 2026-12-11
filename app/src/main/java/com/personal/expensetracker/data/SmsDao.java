package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface SmsDao {
    @Query("SELECT * FROM sms_senders ORDER BY sender_address COLLATE NOCASE")
    LiveData<List<SmsSenderEntity>> observeSenders();

    @Query("SELECT EXISTS(SELECT 1 FROM sms_senders WHERE normalized_sender = :normalizedSender)")
    boolean isSenderAllowed(String normalizedSender);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertSender(SmsSenderEntity sender);

    @Query("DELETE FROM sms_senders WHERE id = :senderId")
    int deleteSender(long senderId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertCandidate(SmsCandidateEntity candidate);

    @Query("SELECT * FROM sms_candidates ORDER BY received_at DESC, id DESC")
    LiveData<List<SmsCandidateEntity>> observeCandidates();

    @Query("SELECT * FROM sms_candidates WHERE id = :candidateId LIMIT 1")
    SmsCandidateEntity findCandidate(long candidateId);

    @Query("DELETE FROM sms_candidates WHERE id = :candidateId")
    int deleteCandidate(long candidateId);

    @Query("SELECT * FROM categories WHERE category_type = :type ORDER BY category_name COLLATE NOCASE")
    List<CategoryEntity> findCategoriesByType(String type);
}
