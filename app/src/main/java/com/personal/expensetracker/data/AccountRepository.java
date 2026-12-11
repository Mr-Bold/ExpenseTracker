package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;

import java.util.List;

public final class AccountRepository {
    private final AccountDao accountDao;

    public AccountRepository(AccountDao accountDao) {
        this.accountDao = accountDao;
    }

    public LiveData<List<AccountEntity>> observeActiveAccounts() {
        return accountDao.observeActiveAccounts();
    }

    public LiveData<List<AccountSummary>> observeActiveAccountSummaries() {
        return accountDao.observeActiveAccountSummaries();
    }

    public LiveData<Long> observeActiveCurrentBalancePesewas() {
        return accountDao.observeActiveCurrentBalancePesewas();
    }

    public void save(AccountEntity account) {
        if (account.id == 0) {
            accountDao.insert(account);
        } else if (accountDao.update(account) != 1) {
            throw new IllegalStateException("The account could not be updated.");
        }
    }

    public void archive(long accountId) {
        if (accountDao.archive(accountId) != 1) {
            throw new IllegalStateException("The account could not be archived.");
        }
    }
}
