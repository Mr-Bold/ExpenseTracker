package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AccountEntity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.CategoryEntity;
import com.personal.expensetracker.data.TransactionEntity;
import com.personal.expensetracker.data.TransactionRepository;
import com.personal.expensetracker.ui.TransactionViewModel.OperationType;
import com.personal.expensetracker.util.Money;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TransactionEditorActivity extends SecureActivity {
    private static final String TAG = "TransactionEditor";
    private static final String EXTRA_TRANSACTION_ID =
            "com.personal.expensetracker.TRANSACTION_ID";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private TransactionViewModel viewModel;
    private Spinner accountSpinner;
    private Spinner destinationSpinner;
    private Spinner categorySpinner;
    private EditText amountInput;
    private EditText descriptionInput;
    private TextView dateButton;
    private TextView formError;
    private MaterialButton incomeButton;
    private MaterialButton expenseButton;
    private MaterialButton transferButton;
    private MaterialButton saveButton;
    private View categoryRow;
    private View destinationLabel;
    private List<AccountEntity> accounts = new ArrayList<>();
    private List<CategoryEntity> categories = new ArrayList<>();
    private ArrayAdapter<String> accountAdapter;
    private ArrayAdapter<String> categoryAdapter;
    private androidx.lifecycle.LiveData<List<CategoryEntity>> categorySource;
    private androidx.lifecycle.Observer<List<CategoryEntity>> categoryObserver;
    private String transactionType = TransactionRepository.TYPE_EXPENSE;
    private String transferGroupId;
    private long transactionDate = System.currentTimeMillis();
    private long selectedAccountId = -1;
    private long selectedDestinationAccountId = -1;
    private Long selectedCategoryId;
    private TransactionEntity existingTransaction;
    private boolean isEditing;
    private boolean isTransferEdit;
    private boolean storageReady;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transaction_editor);

        TextView title = findViewById(R.id.page_header_title);
        title.setText(R.string.transaction_add);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());

        accountSpinner = findViewById(R.id.transaction_account_spinner);
        destinationSpinner = findViewById(R.id.transaction_destination_spinner);
        categorySpinner = findViewById(R.id.transaction_category_spinner);
        amountInput = findViewById(R.id.transaction_amount_input);
        descriptionInput = findViewById(R.id.transaction_description_input);
        dateButton = findViewById(R.id.transaction_date_button);
        formError = findViewById(R.id.transaction_form_error);
        categoryRow = findViewById(R.id.transaction_category_section);
        destinationLabel = findViewById(R.id.transaction_destination_label);
        incomeButton = findViewById(R.id.type_income);
        expenseButton = findViewById(R.id.type_expense);
        transferButton = findViewById(R.id.type_transfer);
        saveButton = findViewById(R.id.save_transaction_button);

        incomeButton.setOnClickListener(view ->
                setTransactionType(TransactionRepository.TYPE_INCOME));
        expenseButton.setOnClickListener(view ->
                setTransactionType(TransactionRepository.TYPE_EXPENSE));
        transferButton.setOnClickListener(view ->
                setTransactionType(TransactionRepository.TYPE_TRANSFER_OUT));
        dateButton.setOnClickListener(view -> showDatePicker());
        findViewById(R.id.add_category_button).setOnClickListener(view -> showAddCategoryDialog());
        saveButton.setEnabled(false);
        accountSpinner.setEnabled(false);
        destinationSpinner.setEnabled(false);
        categorySpinner.setEnabled(false);
        dateButton.setEnabled(false);
        findViewById(R.id.add_category_button).setEnabled(false);
        saveButton.setOnClickListener(view -> saveTransaction());
        updateDateButton();
        updateTypeControls();

        long transactionId = getIntent().getLongExtra(EXTRA_TRANSACTION_ID, 0);
        isEditing = transactionId > 0;
        if (isEditing) {
            title.setText(R.string.transaction_edit);
        }
        requestUnlock(() -> initializeStorage(transactionId));
    }

    private void initializeStorage(long transactionId) {
        storageExecutor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(getApplicationContext());
                database.getOpenHelper().getWritableDatabase();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    TransactionRepository repository = new TransactionRepository(database);
                    TransactionViewModelFactory factory =
                            new TransactionViewModelFactory(repository);
                    viewModel = new androidx.lifecycle.ViewModelProvider(this, factory)
                            .get(TransactionViewModel.class);
                    storageReady = true;
                    accountSpinner.setEnabled(true);
                    destinationSpinner.setEnabled(true);
                    categorySpinner.setEnabled(true);
                    dateButton.setEnabled(true);
                    findViewById(R.id.add_category_button).setEnabled(true);
                    updateTypeControls();
                    observeViewModel();
                    if (transactionId > 0) {
                        observeTransactionForEdit(transactionId);
                    } else {
                        observeCategoriesForCurrentType();
                    }
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Transaction storage could not be initialized.", exception);
                new Handler(Looper.getMainLooper()).post(() ->
                        showError(getString(R.string.transaction_data_error)));
            }
        });
    }

    private void observeViewModel() {
        viewModel.observeActiveAccounts().observe(this, this::updateAccountChoices);
        viewModel.getOperationResult().observe(this, result -> {
            if (result == null) {
                return;
            }
            if (!result.successful) {
                String message = result.errorMessage == null
                        ? getString(R.string.transaction_error)
                        : result.errorMessage;
                saveButton.setEnabled(storageReady && !accounts.isEmpty());
                showError(message);
                if (result.operationType == OperationType.CATEGORY) {
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                }
                return;
            }

            if (result.operationType == OperationType.CATEGORY) {
                Toast.makeText(this, R.string.transaction_category_added, Toast.LENGTH_SHORT)
                        .show();
                return;
            }

            int message;
            if (result.operationType == OperationType.UPDATE) {
                message = R.string.transaction_update;
            } else if (TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType)) {
                message = R.string.transaction_save_transfer;
            } else if (TransactionRepository.TYPE_INCOME.equals(transactionType)) {
                message = R.string.transaction_save_income;
            } else {
                message = R.string.transaction_save_expense;
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void observeTransactionForEdit(long transactionId) {
        viewModel.observeTransaction(transactionId).observe(this, transaction -> {
            if (transaction == null || existingTransaction != null) {
                return;
            }
            existingTransaction = transaction;
            transferGroupId = transaction.transferGroupId;
            isTransferEdit = transferGroupId != null;
            selectedAccountId = transaction.accountId;
            selectedDestinationAccountId = transaction.relatedAccountId == null
                    ? -1
                    : transaction.relatedAccountId;
            selectAccount(accountSpinner, selectedAccountId);
            selectAccount(destinationSpinner, selectedDestinationAccountId);
            selectedCategoryId = transaction.categoryId;
            transactionDate = transaction.transactionDate;
            amountInput.setText(Money.formatAmount(transaction.amountPesewas));
            descriptionInput.setText(transaction.description);
            transactionType = transaction.transactionType;
            if (TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType)) {
                transactionType = TransactionRepository.TYPE_TRANSFER_OUT;
            }
            updateTypeControls();
            updateDateButton();
            observeCategoriesForCurrentType();
        });
    }

    private void updateAccountChoices(List<AccountEntity> accountList) {
        accounts = new ArrayList<>(accountList);
        List<String> names = new ArrayList<>();
        for (AccountEntity account : accounts) {
            names.add(account.accountName);
        }
        accountAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                names);
        accountAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        accountSpinner.setAdapter(accountAdapter);
        destinationSpinner.setAdapter(accountAdapter);
        selectAccount(accountSpinner, selectedAccountId);
        selectAccount(destinationSpinner, selectedDestinationAccountId);
        saveButton.setEnabled(storageReady && !accounts.isEmpty());
        if (accounts.isEmpty()) {
            showError(getString(R.string.transaction_accounts_required));
        } else if (TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType)
                && accounts.size() < 2) {
            showError(getString(R.string.transaction_transfer_accounts_required));
        } else {
            clearError();
        }
    }

    private void selectAccount(Spinner spinner, long accountId) {
        if (accountId <= 0) {
            return;
        }
        for (int index = 0; index < accounts.size(); index++) {
            if (accounts.get(index).id == accountId) {
                spinner.setSelection(index);
                return;
            }
        }
    }

    private void observeCategoriesForCurrentType() {
        if (categorySource != null && categoryObserver != null) {
            categorySource.removeObserver(categoryObserver);
        }
        if (TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType)) {
            categoryRow.setVisibility(View.GONE);
            return;
        }

        categoryRow.setVisibility(View.VISIBLE);
        categorySource = viewModel.observeCategories(transactionType);
        categoryObserver = categoryList -> {
            categories = new ArrayList<>(categoryList);
            List<String> names = new ArrayList<>();
            for (CategoryEntity category : categories) {
                names.add(category.categoryName);
            }
            categoryAdapter = new ArrayAdapter<>(
                    this,
                    android.R.layout.simple_spinner_item,
                    names);
            categoryAdapter.setDropDownViewResource(
                    android.R.layout.simple_spinner_dropdown_item);
            categorySpinner.setAdapter(categoryAdapter);
            selectCategory(selectedCategoryId);
        };
        categorySource.observe(this, categoryObserver);
    }

    private void selectCategory(@Nullable Long categoryId) {
        if (categoryId == null) {
            return;
        }
        for (int index = 0; index < categories.size(); index++) {
            if (categories.get(index).id == categoryId) {
                categorySpinner.setSelection(index);
                return;
            }
        }
    }

    private void setTransactionType(String type) {
        if ((isEditing && !isTransferEdit
                && TransactionRepository.TYPE_TRANSFER_OUT.equals(type))
                || (isTransferEdit && !TransactionRepository.TYPE_TRANSFER_OUT.equals(type))) {
            return;
        }
        transactionType = type;
        selectedCategoryId = null;
        updateTypeControls();
        observeCategoriesForCurrentType();
        clearError();
    }

    private void updateTypeControls() {
        styleTypeButton(incomeButton,
                TransactionRepository.TYPE_INCOME.equals(transactionType));
        styleTypeButton(expenseButton,
                TransactionRepository.TYPE_EXPENSE.equals(transactionType));
        styleTypeButton(transferButton,
                TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType));
        incomeButton.setEnabled(storageReady && !isTransferEdit);
        expenseButton.setEnabled(storageReady && !isTransferEdit);
        transferButton.setEnabled(storageReady && !isEditing);
        boolean isTransfer = TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType);
        destinationLabel.setVisibility(isTransfer ? View.VISIBLE : View.GONE);
        destinationSpinner.setVisibility(isTransfer ? View.VISIBLE : View.GONE);
        categoryRow.setVisibility(isTransfer ? View.GONE : View.VISIBLE);
    }

    private void styleTypeButton(MaterialButton button, boolean selected) {
        int backgroundColor = getColor(selected
                ? R.color.transaction_filter_selected_background
                : R.color.transaction_filter_unselected_background);
        int textColor = getColor(selected
                ? R.color.transaction_filter_selected_text
                : R.color.transaction_filter_unselected_text);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(backgroundColor));
        button.setTextColor(textColor);
        button.setStrokeColor(android.content.res.ColorStateList.valueOf(
                getColor(R.color.transaction_filter_stroke)));
    }

    private void showDatePicker() {
        Calendar selectedDate = Calendar.getInstance();
        selectedDate.setTimeInMillis(transactionDate);
        new android.app.DatePickerDialog(
                this,
                (DatePicker picker, int year, int month, int day) -> {
                    selectedDate.set(Calendar.YEAR, year);
                    selectedDate.set(Calendar.MONTH, month);
                    selectedDate.set(Calendar.DAY_OF_MONTH, day);
                    transactionDate = selectedDate.getTimeInMillis();
                    updateDateButton();
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH))
                .show();
    }

    private void updateDateButton() {
        dateButton.setText(DateFormat.getDateInstance(DateFormat.MEDIUM)
                .format(new Date(transactionDate)));
    }

    private void showAddCategoryDialog() {
        if (TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType)) {
            return;
        }
        EditText nameInput = new EditText(this);
        nameInput.setHint(R.string.transaction_category_name_hint);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.transaction_add_category)
                .setView(nameInput)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        nameInput.setError(getString(R.string.transaction_category_name_hint));
                        return;
                    }
                    viewModel.addCategory(name, transactionType);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void saveTransaction() {
        clearError();
        if (accounts.isEmpty()) {
            showError(getString(R.string.transaction_accounts_required));
            return;
        }

        long amountPesewas;
        try {
            amountPesewas = Money.parsePesewas(amountInput.getText().toString());
        } catch (IllegalArgumentException exception) {
            amountInput.setError(exception.getMessage());
            return;
        }
        if (amountPesewas <= 0) {
            amountInput.setError(getString(R.string.transaction_amount_required));
            return;
        }

        int sourcePosition = accountSpinner.getSelectedItemPosition();
        if (sourcePosition < 0 || sourcePosition >= accounts.size()) {
            showError(getString(R.string.transaction_select_account));
            return;
        }
        AccountEntity sourceAccount = accounts.get(sourcePosition);
        String description = descriptionInput.getText().toString().trim();
        String normalizedDescription = description.isEmpty() ? null : description;

        if (TransactionRepository.TYPE_TRANSFER_OUT.equals(transactionType)) {
            int destinationPosition = destinationSpinner.getSelectedItemPosition();
            if (destinationPosition < 0 || destinationPosition >= accounts.size()) {
                showError(getString(R.string.transaction_transfer_accounts_required));
                return;
            }
            long destinationAccountId = accounts.get(destinationPosition).id;
            if (sourceAccount.id == destinationAccountId) {
                showError(getString(R.string.transaction_transfer_different_accounts));
                return;
            }
            saveButton.setEnabled(false);
            viewModel.saveTransfer(
                    sourceAccount.id,
                    destinationAccountId,
                    amountPesewas,
                    normalizedDescription,
                    transactionDate,
                    transferGroupId);
            return;
        }

        int categoryPosition = categorySpinner.getSelectedItemPosition();
        if (categoryPosition < 0 || categoryPosition >= categories.size()) {
            showError(getString(R.string.transaction_select_category));
            return;
        }
        CategoryEntity category = categories.get(categoryPosition);
        saveButton.setEnabled(false);
        TransactionEntity transaction = existingTransaction == null
                ? new TransactionEntity(
                        sourceAccount.id,
                        category.id,
                        transactionType,
                        amountPesewas,
                        normalizedDescription,
                        transactionDate,
                        null,
                        "MANUAL",
                        null,
                        null,
                        null,
                        "COMPLETED",
                        System.currentTimeMillis(),
                        System.currentTimeMillis())
                : existingTransaction;
        transaction.accountId = sourceAccount.id;
        transaction.categoryId = category.id;
        transaction.transactionType = transactionType;
        transaction.amountPesewas = amountPesewas;
        transaction.description = normalizedDescription;
        transaction.transactionDate = transactionDate;
        viewModel.saveIncomeOrExpense(transaction);
    }

    private void showError(String message) {
        formError.setText(message);
        formError.setVisibility(View.VISIBLE);
    }

    private void clearError() {
        formError.setText("");
        formError.setVisibility(View.GONE);
    }

    @Override
    protected void onAuthenticationCancelled() {
        finish();
    }

    @Override
    protected void onDestroy() {
        storageExecutor.shutdown();
        super.onDestroy();
    }
}
