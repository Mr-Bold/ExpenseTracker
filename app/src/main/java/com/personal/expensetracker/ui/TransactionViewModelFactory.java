package com.personal.expensetracker.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.personal.expensetracker.data.TransactionRepository;

public final class TransactionViewModelFactory implements ViewModelProvider.Factory {
    private final TransactionRepository repository;

    public TransactionViewModelFactory(TransactionRepository repository) {
        this.repository = repository;
    }

    @NonNull
    @Override
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(TransactionViewModel.class)) {
            return modelClass.cast(new TransactionViewModel(repository));
        }
        throw new IllegalArgumentException("Unsupported ViewModel type.");
    }
}
