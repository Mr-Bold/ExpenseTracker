package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.personal.expensetracker.data.AccountEntity;
import com.personal.expensetracker.data.CategoryEntity;
import com.personal.expensetracker.data.TransactionEntity;
import com.personal.expensetracker.data.TransactionListItem;
import com.personal.expensetracker.data.TransactionRepository;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TransactionViewModel extends ViewModel {
    private static final String TAG = "TransactionViewModel";

    private final TransactionRepository repository;
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<OperationResult> operationResult = new MutableLiveData<>();
    private final MutableLiveData<String> filterType = new MutableLiveData<>(
            TransactionRepository.TYPE_ALL);
    private final LiveData<List<TransactionListItem>> transactions;

    public TransactionViewModel(TransactionRepository repository) {
        this.repository = repository;
        transactions = Transformations.switchMap(filterType, repository::observeTransactions);
    }

    public LiveData<List<TransactionListItem>> getTransactions() {
        return transactions;
    }

    public void setFilterType(String filter) {
        filterType.setValue(filter);
    }

    public LiveData<List<AccountEntity>> observeActiveAccounts() {
        return repository.observeActiveAccounts();
    }

    public LiveData<List<CategoryEntity>> observeCategories(String type) {
        return repository.observeCategories(type);
    }

    public void addCategory(String name, String type) {
        databaseExecutor.execute(() -> {
            try {
                repository.addCategory(name, type);
                operationResult.postValue(OperationResult.success(OperationType.CATEGORY));
            } catch (IllegalArgumentException exception) {
                operationResult.postValue(OperationResult.failure(
                        OperationType.CATEGORY,
                        exception.getMessage()));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Failed to add category.", exception);
                operationResult.postValue(OperationResult.failure(
                        OperationType.CATEGORY,
                        null));
            }
        });
    }

    public LiveData<TransactionEntity> observeTransaction(long transactionId) {
        return repository.observeTransaction(transactionId);
    }

    public LiveData<OperationResult> getOperationResult() {
        return operationResult;
    }

    public void saveIncomeOrExpense(TransactionEntity transaction) {
        databaseExecutor.execute(() -> {
            try {
                repository.saveIncomeOrExpense(transaction);
                operationResult.postValue(OperationResult.success(
                        transaction.id == 0 ? OperationType.SAVE : OperationType.UPDATE));
            } catch (IllegalArgumentException exception) {
                operationResult.postValue(OperationResult.failure(
                        OperationType.SAVE,
                        exception.getMessage()));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Failed to save transaction.", exception);
                operationResult.postValue(OperationResult.failure(
                        OperationType.SAVE,
                        null));
            }
        });
    }

    public void saveTransfer(
            long sourceAccountId,
            long destinationAccountId,
            long amountPesewas,
            String description,
            long transactionDate,
            String existingGroupId) {
        databaseExecutor.execute(() -> {
            try {
                repository.saveTransfer(
                        sourceAccountId,
                        destinationAccountId,
                        amountPesewas,
                        description,
                        transactionDate,
                        existingGroupId);
                operationResult.postValue(OperationResult.success(
                        existingGroupId == null ? OperationType.SAVE : OperationType.UPDATE));
            } catch (IllegalArgumentException exception) {
                operationResult.postValue(OperationResult.failure(
                        OperationType.SAVE,
                        exception.getMessage()));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Failed to save transfer.", exception);
                operationResult.postValue(OperationResult.failure(
                        OperationType.SAVE,
                        null));
            }
        });
    }

    public void delete(long transactionId) {
        databaseExecutor.execute(() -> {
            try {
                repository.delete(transactionId);
                operationResult.postValue(OperationResult.success(OperationType.DELETE));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Failed to delete transaction.", exception);
                operationResult.postValue(OperationResult.failure(
                        OperationType.DELETE,
                        null));
            }
        });
    }

    @Override
    protected void onCleared() {
        databaseExecutor.shutdown();
    }

    public enum OperationType {
        SAVE,
        UPDATE,
        DELETE,
        CATEGORY
    }

    public static final class OperationResult {
        public final boolean successful;
        public final OperationType operationType;
        public final String errorMessage;

        private OperationResult(
                boolean successful,
                OperationType operationType,
                String errorMessage) {
            this.successful = successful;
            this.operationType = operationType;
            this.errorMessage = errorMessage;
        }

        private static OperationResult success(OperationType type) {
            return new OperationResult(true, type, null);
        }

        private static OperationResult failure(OperationType type, String errorMessage) {
            return new OperationResult(false, type, errorMessage);
        }
    }
}
