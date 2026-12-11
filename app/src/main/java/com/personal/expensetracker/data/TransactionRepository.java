package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;

import java.util.List;
import java.util.UUID;

public final class TransactionRepository {
    public static final String TYPE_ALL = "ALL";
    public static final String TYPE_INCOME = "INCOME";
    public static final String TYPE_EXPENSE = "EXPENSE";
    public static final String TYPE_TRANSFER_IN = "TRANSFER_IN";
    public static final String TYPE_TRANSFER_OUT = "TRANSFER_OUT";
    private static final String SOURCE_MANUAL = "MANUAL";
    private static final String SOURCE_SMS = "SMS";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private final AppDatabase database;
    private final TransactionDao transactionDao;
    private final AccountDao accountDao;
    private final CategoryDao categoryDao;

    public TransactionRepository(AppDatabase database) {
        this.database = database;
        transactionDao = database.transactionDao();
        accountDao = database.accountDao();
        categoryDao = database.categoryDao();
    }

    public LiveData<List<TransactionListItem>> observeTransactions(String filterType) {
        return transactionDao.observeByType(filterType);
    }

    public LiveData<List<AccountEntity>> observeActiveAccounts() {
        return accountDao.observeActiveAccounts();
    }

    public LiveData<List<CategoryEntity>> observeCategories(String type) {
        return categoryDao.observeByType(type);
    }

    public void addCategory(String name, String type) {
        String normalizedName = name.trim();
        if (normalizedName.isEmpty()) {
            throw new IllegalArgumentException("Enter a category name.");
        }
        if (!TYPE_INCOME.equals(type) && !TYPE_EXPENSE.equals(type)) {
            throw new IllegalArgumentException("Choose income or expense for the category.");
        }
        long categoryId = categoryDao.insert(
                new CategoryEntity(normalizedName, type, null, false));
        if (categoryId == -1) {
            throw new IllegalArgumentException("That category already exists.");
        }
    }

    public LiveData<TransactionEntity> observeTransaction(long transactionId) {
        return transactionDao.observeById(transactionId);
    }

    public void saveIncomeOrExpense(TransactionEntity transaction) {
        saveIncomeOrExpense(transaction, SOURCE_MANUAL);
    }

    public void saveRecognizedIncomeOrExpense(TransactionEntity transaction) {
        saveIncomeOrExpense(transaction, SOURCE_SMS);
    }

    private void saveIncomeOrExpense(TransactionEntity transaction, String source) {
        if (!TYPE_INCOME.equals(transaction.transactionType)
                && !TYPE_EXPENSE.equals(transaction.transactionType)) {
            throw new IllegalArgumentException("Select income or expense.");
        }
        if (transaction.amountPesewas <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (accountDao.findActiveById(transaction.accountId) == null) {
            throw new IllegalArgumentException("Select an active account.");
        }
        if (transaction.categoryId == null) {
            throw new IllegalArgumentException("Select a category.");
        }
        CategoryEntity category = categoryDao.findById(transaction.categoryId);
        if (category == null || !transaction.transactionType.equals(category.categoryType)) {
            throw new IllegalArgumentException("Select a category for this transaction type.");
        }

        transaction.transferGroupId = null;
        transaction.relatedAccountId = null;
        transaction.source = source;
        transaction.status = STATUS_COMPLETED;
        transaction.updatedAt = System.currentTimeMillis();
        if (transaction.id == 0) {
            transaction.createdAt = transaction.updatedAt;
            transactionDao.insert(transaction);
        } else {
            TransactionEntity existing = transactionDao.findById(transaction.id);
            if (existing == null
                    || existing.transferGroupId != null
                    || transactionDao.update(transaction) != 1) {
                throw new IllegalStateException("The transaction could not be updated.");
            }
        }
    }

    public void saveTransfer(
            long sourceAccountId,
            long destinationAccountId,
            long amountPesewas,
            String description,
            long transactionDate,
            String existingGroupId) {
        saveTransfer(
                sourceAccountId,
                destinationAccountId,
                amountPesewas,
                description,
                transactionDate,
                existingGroupId,
                SOURCE_MANUAL,
                null);
    }

    public void saveRecognizedTransfer(
            long sourceAccountId,
            long destinationAccountId,
            long amountPesewas,
            String description,
            long transactionDate,
            String reference) {
        saveTransfer(
                sourceAccountId,
                destinationAccountId,
                amountPesewas,
                description,
                transactionDate,
                null,
                SOURCE_SMS,
                reference);
    }

    private void saveTransfer(
            long sourceAccountId,
            long destinationAccountId,
            long amountPesewas,
            String description,
            long transactionDate,
            String existingGroupId,
            String source,
            String reference) {
        if (sourceAccountId == destinationAccountId) {
            throw new IllegalArgumentException("Choose two different accounts.");
        }
        if (amountPesewas <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (accountDao.findActiveById(sourceAccountId) == null
                || accountDao.findActiveById(destinationAccountId) == null) {
            throw new IllegalArgumentException("Choose two active accounts.");
        }

        String groupId = existingGroupId == null ? UUID.randomUUID().toString() : existingGroupId;
        long now = System.currentTimeMillis();
        TransactionEntity outgoing = new TransactionEntity(
                sourceAccountId,
                null,
                TYPE_TRANSFER_OUT,
                amountPesewas,
                description,
                transactionDate,
                reference,
                source,
                groupId,
                destinationAccountId,
                null,
                STATUS_COMPLETED,
                now,
                now);
        TransactionEntity incoming = new TransactionEntity(
                destinationAccountId,
                null,
                TYPE_TRANSFER_IN,
                amountPesewas,
                description,
                transactionDate,
                reference,
                source,
                groupId,
                sourceAccountId,
                null,
                STATUS_COMPLETED,
                now,
                now);

        database.runInTransaction(() -> {
            if (existingGroupId != null) {
                List<TransactionEntity> existingEntries =
                        transactionDao.findTransferGroup(existingGroupId);
                if (existingEntries.size() != 2) {
                    throw new IllegalStateException("The transfer could not be updated.");
                }
                transactionDao.deleteTransferGroup(existingGroupId);
            }
            transactionDao.insert(outgoing);
            transactionDao.insert(incoming);
        });
    }

    public void delete(long transactionId) {
        TransactionEntity transaction = transactionDao.findById(transactionId);
        if (transaction == null) {
            throw new IllegalStateException("The transaction no longer exists.");
        }
        if (transaction.transferGroupId != null) {
            database.runInTransaction(() -> {
                if (transactionDao.deleteTransferGroup(transaction.transferGroupId) != 2) {
                    throw new IllegalStateException("The transfer could not be deleted.");
                }
            });
        } else if (transactionDao.deleteById(transactionId) != 1) {
            throw new IllegalStateException("The transaction could not be deleted.");
        }
    }
}
