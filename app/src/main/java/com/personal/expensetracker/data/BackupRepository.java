package com.personal.expensetracker.data;

import org.json.JSONException;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class BackupRepository {
    private final AppDatabase database;
    private final BackupDao backupDao;

    public BackupRepository(AppDatabase database) {
        this.database = database;
        this.backupDao = database.backupDao();
    }

    BackupData createBackupData() {
        return database.runInTransaction(() -> new BackupData(
                    backupDao.getAccounts(),
                    backupDao.getCategories(),
                    backupDao.getTransactions(),
                    backupDao.getBudgets(),
                    backupDao.getSavingsGoals(),
                    backupDao.getSavingsContributions(),
                    backupDao.getSmsSenders(),
                    database.profileDao().getProfile()));
    }

    public byte[] createEncryptedBackup(char[] password)
            throws JSONException, GeneralSecurityException, IOException {
        byte[] plaintext = createBackupData().toJsonBytes();
        try {
            return BackupCrypto.encrypt(plaintext, password);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    public static RestorePreview prepareRestore(byte[] encryptedBackup, char[] password)
            throws JSONException, GeneralSecurityException, IOException {
        byte[] plaintext = BackupCrypto.decrypt(encryptedBackup, password);
        try {
            return new RestorePreview(BackupData.fromJsonBytes(plaintext));
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    public void restore(RestorePreview preview) {
        BackupData data = preview.data;
        database.runInTransaction(() -> {
            backupDao.deleteSmsCandidates();
            backupDao.deleteSmsSenders();
            backupDao.deleteSavingsContributions();
            backupDao.deleteTransactions();
            backupDao.deleteBudgets();
            backupDao.deleteSavingsGoals();
            backupDao.deleteAccounts();
            backupDao.deleteCategories();
            database.profileDao().deleteProfile();

            backupDao.insertCategories(data.categories);
            backupDao.insertAccounts(data.accounts);
            backupDao.insertBudgets(data.budgets);
            backupDao.insertSavingsGoals(data.savingsGoals);
            backupDao.insertSavingsContributions(data.savingsContributions);
            backupDao.insertTransactions(transactionsWithoutReversalLinks(data.transactions));
            for (TransactionEntity transaction : data.transactions) {
                if (transaction.reversedTransactionId != null
                        && backupDao.setReversedTransactionId(
                                transaction.id,
                                transaction.reversedTransactionId) != 1) {
                    throw new IllegalStateException(
                            "A reversed transaction could not be restored.");
                }
            }
            backupDao.insertSmsSenders(data.smsSenders);
            if (data.profile != null) {
                database.profileDao().save(data.profile);
            }
        });
    }

    public static final class RestorePreview {
        private final BackupData data;

        private RestorePreview(BackupData data) {
            this.data = data;
        }

        public int getRecordCount() {
            return data.totalRows();
        }

        public int getAccountCount() {
            return data.accounts.size();
        }

        public int getTransactionCount() {
            return data.transactions.size();
        }

    }

    private static List<TransactionEntity> transactionsWithoutReversalLinks(
            List<TransactionEntity> transactions) {
        List<TransactionEntity> rows = new ArrayList<>(transactions.size());
        for (TransactionEntity transaction : transactions) {
            TransactionEntity row = new TransactionEntity(
                    transaction.accountId,
                    transaction.categoryId,
                    transaction.transactionType,
                    transaction.amountPesewas,
                    transaction.description,
                    transaction.transactionDate,
                    transaction.reference,
                    transaction.source,
                    transaction.transferGroupId,
                    transaction.relatedAccountId,
                    null,
                    transaction.status,
                    transaction.createdAt,
                    transaction.updatedAt);
            row.id = transaction.id;
            rows.add(row);
        }
        return rows;
    }
}
