package com.personal.expensetracker.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.personal.expensetracker.data.PlanningRepository;

public final class PlanningViewModelFactory implements ViewModelProvider.Factory {
    private final PlanningRepository repository;

    public PlanningViewModelFactory(PlanningRepository repository) {
        this.repository = repository;
    }

    @NonNull
    @Override
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(PlanningViewModel.class)) {
            return modelClass.cast(new PlanningViewModel(repository));
        }
        throw new IllegalArgumentException("Unsupported ViewModel type.");
    }
}
