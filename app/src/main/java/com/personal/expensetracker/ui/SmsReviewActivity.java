package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AccountEntity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.CategoryEntity;
import com.personal.expensetracker.data.SmsCandidateEntity;
import com.personal.expensetracker.data.SmsRepository;
import com.personal.expensetracker.data.TransactionEntity;
import com.personal.expensetracker.data.TransactionRepository;
import com.personal.expensetracker.util.Money;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SmsReviewActivity extends SecureActivity {
    private static final String TAG = "SmsReviewActivity";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private SmsRepository smsRepository;
    private LinearLayout candidateList;
    private TextView emptyState;
    private TextView errorView;
    private List<AccountEntity> accounts = new ArrayList<>();
    private List<CategoryEntity> categories = new ArrayList<>();
    private ArrayAdapter<String> accountAdapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sms_review);

        candidateList = findViewById(R.id.sms_review_list);
        emptyState = findViewById(R.id.sms_review_empty);
        errorView = findViewById(R.id.sms_review_error);
        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.sms_review_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        requestUnlock(this::initializeStorage);
    }

    private void initializeStorage() {
        storageExecutor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(getApplicationContext());
                database.getOpenHelper().getWritableDatabase();
                SmsRepository repository = new SmsRepository(database);
                List<AccountEntity> activeAccounts = repository.getActiveAccounts();
                List<CategoryEntity> allCategories = repository.getCategories();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    smsRepository = repository;
                    accounts = new ArrayList<>(activeAccounts);
                    categories = new ArrayList<>(allCategories);
                    List<String> accountNames = new ArrayList<>();
                    for (AccountEntity account : accounts) {
                        accountNames.add(account.accountName);
                    }
                    accountAdapter = new ArrayAdapter<>(
                            this,
                            android.R.layout.simple_spinner_item,
                            accountNames);
                    accountAdapter.setDropDownViewResource(
                            android.R.layout.simple_spinner_dropdown_item);
                    smsRepository.observeCandidates().observe(this, this::renderCandidates);
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "SMS review storage could not be initialized.", exception);
                new Handler(Looper.getMainLooper()).post(() ->
                        showError(getString(R.string.sms_storage_error)));
            }
        });
    }

    private void renderCandidates(List<SmsCandidateEntity> candidates) {
        candidateList.removeAllViews();
        emptyState.setVisibility(candidates.isEmpty() ? View.VISIBLE : View.GONE);
        for (SmsCandidateEntity candidate : candidates) {
            candidateList.addView(createCandidateCard(candidate));
        }
    }

    private MaterialCardView createCandidateCard(SmsCandidateEntity candidate) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(13));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(12), dp(14), dp(10));
        card.addView(content);

        TextView sender = new TextView(this);
        sender.setText(candidate.senderAddress);
        sender.setTextColor(getColor(R.color.ui_222222));
        sender.setTextSize(16);
        sender.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(sender);

        TextView details = new TextView(this);
        details.setText(getString(
                R.string.sms_candidate_details,
                displayType(candidate.suggestedType),
                Money.formatCedis(candidate.amountPesewas),
                candidate.suggestedCategory == null
                        ? getString(R.string.sms_category_unknown)
                        : candidate.suggestedCategory,
                formatDate(candidate.receivedAt)));
        details.setTextColor(getColor(R.color.ui_555555));
        details.setTextSize(16);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(5);
        content.addView(details, detailParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(8);
        content.addView(actions, actionsParams);

        MaterialButton review = createActionButton(
                R.string.sms_review_action,
                getColor(R.color.ui_ffffff));
        review.setOnClickListener(view -> showReviewDialog(candidate));
        actions.addView(review, weightedButtonParams());

        MaterialButton ignore = createActionButton(R.string.sms_ignore, getColor(R.color.ui_f2e5e3));
        ignore.setOnClickListener(view -> confirmIgnore(candidate));
        LinearLayout.LayoutParams ignoreParams = weightedButtonParams();
        ignoreParams.leftMargin = dp(8);
        actions.addView(ignore, ignoreParams);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(10);
        card.setLayoutParams(cardParams);
        return card;
    }

    private void showReviewDialog(SmsCandidateEntity candidate) {
        if (accounts.isEmpty()) {
            showError(getString(R.string.sms_accounts_required));
            return;
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(6), dp(22), 0);

        TextView messageDetails = new TextView(this);
        messageDetails.setText(getString(
                R.string.sms_review_detail_format,
                candidate.senderAddress,
                Money.formatCedis(candidate.amountPesewas),
                displayType(candidate.suggestedType),
                formatDate(candidate.receivedAt)));
        messageDetails.setTextColor(getColor(R.color.ui_555555));
        form.addView(messageDetails);

        RadioGroup typeGroup = new RadioGroup(this);
        typeGroup.setOrientation(RadioGroup.HORIZONTAL);
        int incomeId = View.generateViewId();
        int expenseId = View.generateViewId();
        int transferId = View.generateViewId();
        typeGroup.addView(createTypeRadio(incomeId, R.string.transaction_type_income));
        typeGroup.addView(createTypeRadio(expenseId, R.string.transaction_type_expense));
        typeGroup.addView(createTypeRadio(transferId, R.string.transaction_type_transfer));
        form.addView(typeGroup);

        EditText amountInput = new EditText(this);
        amountInput.setHint(R.string.transaction_amount_hint);
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setSingleLine(true);
        amountInput.setText(Money.formatAmount(candidate.amountPesewas));
        form.addView(amountInput);

        TextView sourceLabel = addFormLabel(form, R.string.sms_source_account);
        Spinner sourceSpinner = new Spinner(this);
        sourceSpinner.setAdapter(accountAdapter);
        form.addView(sourceSpinner);

        TextView destinationLabel = addFormLabel(form, R.string.sms_destination_account);
        Spinner destinationSpinner = new Spinner(this);
        destinationSpinner.setAdapter(accountAdapter);
        if (accounts.size() > 1) {
            destinationSpinner.setSelection(1);
        }
        form.addView(destinationSpinner);

        TextView categoryLabel = addFormLabel(form, R.string.transaction_select_category);
        Spinner categorySpinner = new Spinner(this);
        form.addView(categorySpinner);

        TextView formError = new TextView(this);
        formError.setTextColor(getColor(R.color.ui_a12622));
        formError.setVisibility(View.GONE);
        form.addView(formError);

        EditText descriptionInput = new EditText(this);
        descriptionInput.setHint(R.string.transaction_description_hint);
        descriptionInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        descriptionInput.setSingleLine(true);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        descriptionParams.topMargin = dp(6);
        form.addView(descriptionInput, descriptionParams);

        String initialType = candidate.suggestedType;
        int initialTypeId = "TRANSFER".equals(initialType)
                ? transferId
                : TransactionRepository.TYPE_INCOME.equals(initialType) ? incomeId : expenseId;
        typeGroup.check(initialTypeId);
        populateCategorySpinner(
                categorySpinner,
                "INCOME".equals(initialType) ? "INCOME" : "EXPENSE",
                candidate.suggestedCategory);
        updateTypeFields(
                initialType,
                sourceLabel,
                sourceSpinner,
                destinationLabel,
                destinationSpinner,
                categoryLabel,
                categorySpinner);

        typeGroup.setOnCheckedChangeListener((group, checkedId) -> {
            String selectedType = checkedId == transferId
                    ? "TRANSFER"
                    : checkedId == incomeId ? "INCOME" : "EXPENSE";
            if (!"TRANSFER".equals(selectedType)) {
                populateCategorySpinner(categorySpinner, selectedType, null);
            }
            formError.setText("");
            formError.setVisibility(View.GONE);
            updateTypeFields(
                    selectedType,
                    sourceLabel,
                    sourceSpinner,
                    destinationLabel,
                    destinationSpinner,
                    categoryLabel,
                    categorySpinner);
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.sms_confirm_transaction)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.sms_confirm_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(button -> {
                    String selectedType = typeGroup.getCheckedRadioButtonId() == transferId
                            ? "TRANSFER"
                            : typeGroup.getCheckedRadioButtonId() == incomeId
                                    ? "INCOME"
                                    : "EXPENSE";
                    long amountPesewas;
                    try {
                        amountPesewas = Money.parsePesewas(
                                amountInput.getText().toString());
                    } catch (IllegalArgumentException exception) {
                        amountInput.setError(exception.getMessage());
                        return;
                    }
                    if (amountPesewas <= 0) {
                        amountInput.setError(getString(R.string.transaction_amount_required));
                        return;
                    }
                    int sourcePosition = sourceSpinner.getSelectedItemPosition();
                    if (sourcePosition < 0 || sourcePosition >= accounts.size()) {
                        showFormError(formError, getString(R.string.sms_accounts_required));
                        return;
                    }
                    if ("TRANSFER".equals(selectedType)) {
                        int destinationPosition = destinationSpinner.getSelectedItemPosition();
                        if (destinationPosition < 0 || destinationPosition >= accounts.size()
                                || sourcePosition == destinationPosition) {
                            showFormError(
                                    formError,
                                    getString(R.string.transaction_transfer_different_accounts));
                            return;
                        }
                        saveTransferCandidate(
                                candidate,
                                accounts.get(sourcePosition).id,
                                accounts.get(destinationPosition).id,
                                amountPesewas,
                                formError,
                                dialog);
                        return;
                    }
                    int categoryPosition = categorySpinner.getSelectedItemPosition();
                    List<CategoryEntity> availableCategories =
                            categoriesForType(selectedType);
                    if (categoryPosition < 0
                            || categoryPosition >= availableCategories.size()) {
                        showFormError(
                                formError,
                                getString(R.string.transaction_select_category));
                        return;
                    }
                    String description = descriptionInput.getText().toString().trim();
                    long now = System.currentTimeMillis();
                    TransactionEntity transaction = new TransactionEntity(
                            accounts.get(sourcePosition).id,
                            availableCategories.get(categoryPosition).id,
                            selectedType,
                            amountPesewas,
                            description.isEmpty() ? null : description,
                            candidate.receivedAt,
                            null,
                            "SMS",
                            null,
                            null,
                            null,
                            "COMPLETED",
                            now,
                            now);
                    saveIncomeExpenseCandidate(candidate, transaction, formError, dialog);
                }));
        dialog.show();
    }

    private RadioButton createTypeRadio(int id, int textId) {
        RadioButton radio = new RadioButton(this);
        radio.setId(id);
        radio.setText(textId);
        radio.setTextSize(16);
        radio.setPadding(0, 0, dp(4), 0);
        return radio;
    }

    private TextView addFormLabel(LinearLayout form, int textId) {
        TextView label = new TextView(this);
        label.setText(textId);
        label.setTextColor(getColor(R.color.ui_555555));
        label.setTextSize(16);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(5);
        form.addView(label, params);
        return label;
    }

    private void updateTypeFields(
            String type,
            TextView sourceLabel,
            Spinner sourceSpinner,
            TextView destinationLabel,
            Spinner destinationSpinner,
            TextView categoryLabel,
            Spinner categorySpinner) {
        boolean transfer = "TRANSFER".equals(type);
        sourceLabel.setText(transfer
                ? R.string.sms_source_account
                : R.string.sms_account);
        destinationLabel.setVisibility(transfer ? View.VISIBLE : View.GONE);
        destinationSpinner.setVisibility(transfer ? View.VISIBLE : View.GONE);
        categoryLabel.setVisibility(transfer ? View.GONE : View.VISIBLE);
        categorySpinner.setVisibility(transfer ? View.GONE : View.VISIBLE);
        sourceSpinner.setVisibility(View.VISIBLE);
    }

    private void populateCategorySpinner(
            Spinner spinner,
            String type,
            @Nullable String suggestedCategory) {
        List<CategoryEntity> available = categoriesForType(type);
        List<String> names = new ArrayList<>();
        int selectedPosition = 0;
        for (int index = 0; index < available.size(); index++) {
            String name = available.get(index).categoryName;
            names.add(name);
            if (suggestedCategory != null
                    && suggestedCategory.equalsIgnoreCase(name)) {
                selectedPosition = index;
            }
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        if (!names.isEmpty()) {
            spinner.setSelection(selectedPosition);
        }
    }

    private List<CategoryEntity> categoriesForType(String type) {
        List<CategoryEntity> available = new ArrayList<>();
        for (CategoryEntity category : categories) {
            if (type.equals(category.categoryType)) {
                available.add(category);
            }
        }
        return available;
    }

    private void saveIncomeExpenseCandidate(
            SmsCandidateEntity candidate,
            TransactionEntity transaction,
            TextView formError,
            AlertDialog dialog) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        storageExecutor.execute(() -> {
            try {
                smsRepository.confirmIncomeOrExpense(candidate.id, transaction);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    dialog.dismiss();
                    clearError();
                    Toast.makeText(this, R.string.sms_transaction_saved, Toast.LENGTH_SHORT)
                            .show();
                });
            } catch (IllegalArgumentException exception) {
                showOperationError(dialog, formError, exception.getMessage());
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Recognized transaction could not be saved.", exception);
                showOperationError(
                        dialog,
                        formError,
                        getString(R.string.sms_operation_error));
            }
        });
    }

    private void saveTransferCandidate(
            SmsCandidateEntity candidate,
            long sourceAccountId,
            long destinationAccountId,
            long amountPesewas,
            TextView formError,
            AlertDialog dialog) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        storageExecutor.execute(() -> {
            try {
                smsRepository.confirmTransfer(
                        candidate.id,
                        sourceAccountId,
                        destinationAccountId,
                        amountPesewas);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    dialog.dismiss();
                    clearError();
                    Toast.makeText(this, R.string.sms_transfer_saved, Toast.LENGTH_SHORT)
                            .show();
                });
            } catch (IllegalArgumentException exception) {
                showOperationError(dialog, formError, exception.getMessage());
            } catch (SQLException | IllegalStateException exception) {
                Log.e(TAG, "Recognized transfer could not be saved.", exception);
                showOperationError(
                        dialog,
                        formError,
                        getString(R.string.sms_operation_error));
            }
        });
    }

    private void showOperationError(
            AlertDialog dialog,
            TextView formError,
            String message) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (!isFinishing() && !isDestroyed()) {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                showFormError(formError, message);
            }
        });
    }

    private void showFormError(TextView formError, String message) {
        formError.setText(message);
        formError.setVisibility(View.VISIBLE);
    }

    private void confirmIgnore(SmsCandidateEntity candidate) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.sms_ignore_title)
                .setMessage(R.string.sms_ignore_message)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.sms_ignore, (dialog, which) ->
                        storageExecutor.execute(() -> {
                            try {
                                smsRepository.deleteCandidate(candidate.id);
                                new Handler(Looper.getMainLooper()).post(() ->
                                        Toast.makeText(
                                                this,
                                                R.string.sms_draft_ignored,
                                                Toast.LENGTH_SHORT).show());
                            } catch (SQLException | IllegalStateException exception) {
                                Log.e(TAG, "SMS draft could not be dismissed.", exception);
                                new Handler(Looper.getMainLooper()).post(() ->
                                        showError(getString(R.string.sms_operation_error)));
                            }
                        }))
                .show();
    }

    private String displayType(String type) {
        if ("TRANSFER".equals(type)) {
            return getString(R.string.transaction_type_transfer);
        }
        return TransactionRepository.TYPE_INCOME.equals(type)
                ? getString(R.string.transaction_type_income)
                : getString(R.string.transaction_type_expense);
    }

    private String formatDate(long timestamp) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(timestamp));
    }

    private MaterialButton createActionButton(int textResource, int tint) {
        MaterialButton button = new MaterialButton(this);
        button.setText(textResource);
        button.setTextColor(getColor(R.color.ui_4a3a1a));
        button.setTextSize(16);
        button.setMinHeight(dp(38));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setCornerRadius(dp(10));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(tint));
        if (tint == getColor(R.color.ui_ffffff)) {
            button.setStrokeWidth(dp(1));
            button.setStrokeColor(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.ui_9a6e00)));
        }
        return button;
    }

    private LinearLayout.LayoutParams weightedButtonParams() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    private void clearError() {
        errorView.setText("");
        errorView.setVisibility(View.GONE);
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
