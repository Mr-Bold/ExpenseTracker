package com.personal.expensetracker.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.personal.expensetracker.data.AccountRepository;

public final class AccountsViewModelFactory implements ViewModelProvider.Factory {
    private final AccountRepository repository;

    public AccountsViewModelFactory(AccountRepository repository) {
        this.repository = repository;
    }

    @NonNull
    @Override
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(AccountsViewModel.class)) {
            return modelClass.cast(new AccountsViewModel(repository));
        }
        throw new IllegalArgumentException("Unsupported ViewModel type.");
    }
}
