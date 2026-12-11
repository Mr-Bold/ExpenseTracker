package com.personal.expensetracker.data;

import android.content.Context;
import android.database.Cursor;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.sqlite.db.SimpleSQLiteQuery;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

@RunWith(AndroidJUnit4.class)
public class SavingsContributionHistoryTest {
    private AppDatabase database;
    private PlanningRepository repository;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        repository = new PlanningRepository(database);
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void deletingContributionOnlyRemovesEntryFromItsOwnGoal() {
        SavingsDao savingsDao = database.savingsDao();
        long firstGoalId = savingsDao.insertGoal(new SavingsGoalEntity(
                "Emergency fund",
                100_000,
                1L,
                1L));
        long secondGoalId = savingsDao.insertGoal(new SavingsGoalEntity(
                "Holiday",
                200_000,
                2L,
                2L));
        long firstContributionId = savingsDao.insertContribution(
                new SavingsContributionEntity(firstGoalId, 5_000, "First", 1L, 1L));
        long secondContributionId = savingsDao.insertContribution(
                new SavingsContributionEntity(secondGoalId, 8_000, "Second", 2L, 2L));

        try {
            repository.deleteContribution(firstGoalId, secondContributionId);
            fail("A contribution from another goal must not be deleted.");
        } catch (IllegalStateException expected) {
            assertNotNull(savingsDao.findContributionById(secondContributionId));
        }

        repository.deleteContribution(firstGoalId, firstContributionId);

        assertNull(savingsDao.findContributionById(firstContributionId));
        assertNotNull(savingsDao.findContributionById(secondContributionId));
        assertEquals(0L, savedForGoal(firstGoalId));
        assertEquals(8_000L, savedForGoal(secondGoalId));
    }

    private long savedForGoal(long goalId) {
        Cursor cursor = database.getOpenHelper().getReadableDatabase().query(
                new SimpleSQLiteQuery(
                        "SELECT COALESCE(SUM(amount_pesewas), 0) " +
                                "FROM savings_contributions WHERE goal_id = ?",
                        new Object[]{goalId}));
        try {
            cursor.moveToFirst();
            return cursor.getLong(0);
        } finally {
            cursor.close();
        }
    }
}
