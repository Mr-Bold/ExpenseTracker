package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.personal.expensetracker.data.AccountEntity;
import com.personal.expensetracker.data.AccountRepository;
import com.personal.expensetracker.data.AccountSummary;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AccountsViewModel extends ViewModel {
    private static final String TAG = "AccountsViewModel";

    private final AccountRepository repository;
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<OperationResult> operationResult = new MutableLiveData<>();

    public AccountsViewModel(AccountRepository repository) {
        this.repository = repository;
    }

    public LiveData<List<AccountEntity>> observeActiveAccounts() {
        return repository.observeActiveAccounts();
    }

    public LiveData<List<AccountSummary>> observeActiveAccountSummaries() {
        return repository.observeActiveAccountSummaries();
    }

    public LiveData<Long> observeActiveCurrentBalancePesewas() {
        return repository.observeActiveCurrentBalancePesewas();
    }

    public LiveData<OperationResult> getOperationResult() {
        return operationResult;
    }

    public void save(AccountEntity account) {
        databaseExecutor.execute(() -> {
            try {
                repository.save(account);
                operationResult.postValue(
                        OperationResult.success(OperationType.SAVE));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Failed to save account.", exception);
                operationResult.postValue(
                        OperationResult.failure(OperationType.SAVE));
            }
        });
    }

    public void archive(long accountId) {
        databaseExecutor.execute(() -> {
            try {
                repository.archive(accountId);
                operationResult.postValue(
                        OperationResult.success(OperationType.ARCHIVE));
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Failed to archive account.", exception);
                operationResult.postValue(
                        OperationResult.failure(OperationType.ARCHIVE));
            }
        });
    }

    @Override
    protected void onCleared() {
        databaseExecutor.shutdown();
    }

    public enum OperationType {
        SAVE,
        ARCHIVE
    }

    public static final class OperationResult {
        public final boolean successful;
        public final OperationType operationType;

        private OperationResult(boolean successful, OperationType operationType) {
            this.successful = successful;
            this.operationType = operationType;
        }

        private static OperationResult success(OperationType operationType) {
            return new OperationResult(true, operationType);
        }

        private static OperationResult failure(OperationType operationType) {
            return new OperationResult(false, operationType);
        }
    }
}
