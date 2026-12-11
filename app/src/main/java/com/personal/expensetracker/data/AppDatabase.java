package com.personal.expensetracker.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import net.sqlcipher.database.SQLiteDatabase;
import net.sqlcipher.database.SupportFactory;

import java.io.IOException;
import java.security.GeneralSecurityException;

@Database(
        entities = {
                AccountEntity.class,
                CategoryEntity.class,
                TransactionEntity.class,
                BudgetEntity.class,
                SavingsGoalEntity.class,
                SavingsContributionEntity.class,
                SmsSenderEntity.class,
                SmsCandidateEntity.class,
                UserProfileEntity.class
        },
        version = 5,
        exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase instance;

    private static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `categories` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`category_name` TEXT NOT NULL, " +
                            "`category_type` TEXT NOT NULL, " +
                            "`icon` TEXT, " +
                            "`is_default` INTEGER NOT NULL)");
            database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                            "`index_categories_category_type_category_name` " +
                            "ON `categories` (`category_type`, `category_name`)");
            createTransactionsTable(database);
            seedCategories(database);
        }
    };

    private static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `budgets` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`category_id` INTEGER NOT NULL, " +
                            "`limit_pesewas` INTEGER NOT NULL, " +
                            "`created_at` INTEGER NOT NULL, " +
                            "`updated_at` INTEGER NOT NULL, " +
                            "FOREIGN KEY(`category_id`) REFERENCES `categories`(`id`) " +
                            "ON UPDATE NO ACTION ON DELETE CASCADE)");
            database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_budgets_category_id` " +
                            "ON `budgets` (`category_id`)");
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `savings_goals` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`goal_name` TEXT NOT NULL, " +
                            "`target_pesewas` INTEGER NOT NULL, " +
                            "`created_at` INTEGER NOT NULL, " +
                            "`updated_at` INTEGER NOT NULL)");
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `savings_contributions` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`goal_id` INTEGER NOT NULL, " +
                            "`amount_pesewas` INTEGER NOT NULL, " +
                            "`note` TEXT, " +
                            "`contribution_date` INTEGER NOT NULL, " +
                            "`created_at` INTEGER NOT NULL, " +
                            "FOREIGN KEY(`goal_id`) REFERENCES `savings_goals`(`id`) " +
                            "ON UPDATE NO ACTION ON DELETE CASCADE)");
            database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_savings_contributions_goal_id` " +
                            "ON `savings_contributions` (`goal_id`)");
            database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_savings_contributions_contribution_date` " +
                            "ON `savings_contributions` (`contribution_date`)");
        }
    };

    private static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sms_senders` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`sender_address` TEXT NOT NULL, " +
                            "`normalized_sender` TEXT NOT NULL, " +
                            "`created_at` INTEGER NOT NULL)");
            database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_sms_senders_normalized_sender` " +
                            "ON `sms_senders` (`normalized_sender`)");
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sms_candidates` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`sender_address` TEXT NOT NULL, " +
                            "`amount_pesewas` INTEGER NOT NULL, " +
                            "`suggested_type` TEXT NOT NULL, " +
                            "`suggested_category` TEXT, " +
                            "`received_at` INTEGER NOT NULL, " +
                            "`source_fingerprint` TEXT NOT NULL)");
            database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                            "`index_sms_candidates_source_fingerprint` " +
                            "ON `sms_candidates` (`source_fingerprint`)");
        }
    };

    private static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_profile` (" +
                            "`id` INTEGER NOT NULL, " +
                            "`display_name` TEXT NOT NULL, " +
                            "`phone_number` TEXT NOT NULL, " +
                            "`updated_at` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`id`))");
        }
    };

    private static final Callback DATABASE_CALLBACK = new Callback() {
        @Override
        public void onCreate(@NonNull SupportSQLiteDatabase database) {
            seedCategories(database);
        }
    };

    public abstract AccountDao accountDao();

    public abstract CategoryDao categoryDao();

    public abstract TransactionDao transactionDao();

    public abstract BudgetDao budgetDao();

    public abstract SavingsDao savingsDao();

    public abstract ReportDao reportDao();

    public abstract SmsDao smsDao();

    public abstract BackupDao backupDao();

    public abstract ProfileDao profileDao();

    public void deleteAllUserData() {
        BackupDao dataDao = backupDao();
        runInTransaction(() -> {
            dataDao.deleteSmsCandidates();
            dataDao.deleteSmsSenders();
            dataDao.deleteSavingsContributions();
            dataDao.deleteTransactions();
            dataDao.deleteBudgets();
            dataDao.deleteSavingsGoals();
            dataDao.deleteAccounts();
            dataDao.deleteCategories();
            profileDao().deleteProfile();
            seedCategories(getOpenHelper().getWritableDatabase());
        });
    }

    public static AppDatabase getInstance(Context context)
            throws GeneralSecurityException, IOException {
        AppDatabase current = instance;
        if (current != null) {
            return current;
        }

        synchronized (AppDatabase.class) {
            current = instance;
            if (current == null) {
                Context appContext = context.getApplicationContext();
                SQLiteDatabase.loadLibs(appContext);
                byte[] passphrase = DatabaseKeyManager.getOrCreatePassphrase(appContext);
                SupportFactory supportFactory = new SupportFactory(passphrase, null, true);
                current = Room.databaseBuilder(
                                appContext,
                                AppDatabase.class,
                                "expense_tracker.db")
                        .openHelperFactory(supportFactory)
                        .addMigrations(
                                MIGRATION_1_2,
                                MIGRATION_2_3,
                                MIGRATION_3_4,
                                MIGRATION_4_5)
                        .addCallback(DATABASE_CALLBACK)
                        .build();
                instance = current;
            }
        }
        return current;
    }

    private static void createTransactionsTable(SupportSQLiteDatabase database) {
        database.execSQL(
                "CREATE TABLE IF NOT EXISTS `transactions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`account_id` INTEGER NOT NULL, " +
                        "`category_id` INTEGER, " +
                        "`transaction_type` TEXT NOT NULL, " +
                        "`amount_pesewas` INTEGER NOT NULL, " +
                        "`description` TEXT, " +
                        "`transaction_date` INTEGER NOT NULL, " +
                        "`reference` TEXT, " +
                        "`source` TEXT NOT NULL, " +
                        "`transfer_group_id` TEXT, " +
                        "`related_account_id` INTEGER, " +
                        "`reversed_transaction_id` INTEGER, " +
                        "`status` TEXT NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "`updated_at` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`account_id`) REFERENCES `accounts`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                        "FOREIGN KEY(`category_id`) REFERENCES `categories`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE SET NULL, " +
                        "FOREIGN KEY(`related_account_id`) REFERENCES `accounts`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                        "FOREIGN KEY(`reversed_transaction_id`) REFERENCES `transactions`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE SET NULL)");
        database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_account_id` " +
                        "ON `transactions` (`account_id`)");
        database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_category_id` " +
                        "ON `transactions` (`category_id`)");
        database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_related_account_id` " +
                        "ON `transactions` (`related_account_id`)");
        database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_transfer_group_id` " +
                        "ON `transactions` (`transfer_group_id`)");
        database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_transaction_date` " +
                        "ON `transactions` (`transaction_date`)");
        database.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_reversed_transaction_id` " +
                        "ON `transactions` (`reversed_transaction_id`)");
    }

    private static void seedCategories(SupportSQLiteDatabase database) {
        String[][] defaults = {
                {"Food", "EXPENSE"},
                {"Transportation", "EXPENSE"},
                {"Education", "EXPENSE"},
                {"Accommodation", "EXPENSE"},
                {"Utilities", "EXPENSE"},
                {"Health", "EXPENSE"},
                {"Shopping", "EXPENSE"},
                {"Entertainment", "EXPENSE"},
                {"Communication", "EXPENSE"},
                {"Family", "EXPENSE"},
                {"Personal care", "EXPENSE"},
                {"Other", "EXPENSE"},
                {"Salary", "INCOME"},
                {"Business", "INCOME"},
                {"Freelance", "INCOME"},
                {"Gifts", "INCOME"},
                {"Allowance", "INCOME"},
                {"Other", "INCOME"}
        };
        for (String[] category : defaults) {
            database.execSQL(
                    "INSERT OR IGNORE INTO `categories` " +
                            "(`category_name`, `category_type`, `icon`, `is_default`) " +
                            "VALUES (?, ?, NULL, 1)",
                    new Object[]{category[0], category[1]});
        }
    }
}
