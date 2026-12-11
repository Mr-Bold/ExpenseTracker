package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.data.TransactionEntity;
import com.personal.expensetracker.data.TransactionListItem;
import com.personal.expensetracker.data.TransactionRepository;
import com.personal.expensetracker.ui.TransactionViewModel.OperationType;
import com.personal.expensetracker.util.Money;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TransactionsActivity extends SecureActivity {
    private static final String TAG = "TransactionsActivity";
    private static final String EXTRA_TRANSACTION_ID =
            "com.personal.expensetracker.TRANSACTION_ID";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private TransactionViewModel viewModel;
    private LinearLayout transactionsList;
    private TextView emptyState;
    private MaterialButton allFilter;
    private MaterialButton incomeFilter;
    private MaterialButton expenseFilter;
    private String currentFilter = TransactionRepository.TYPE_ALL;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transactions);

        transactionsList = findViewById(R.id.transactions_list);
        emptyState = findViewById(R.id.transactions_empty);
        TextView title = findViewById(R.id.page_header_title);
        title.setText(R.string.transactions_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());

        allFilter = findViewById(R.id.filter_all);
        incomeFilter = findViewById(R.id.filter_income);
        expenseFilter = findViewById(R.id.filter_expense);
        allFilter.setOnClickListener(view -> changeFilter(TransactionRepository.TYPE_ALL));
        incomeFilter.setOnClickListener(view -> changeFilter(TransactionRepository.TYPE_INCOME));
        expenseFilter.setOnClickListener(view -> changeFilter(TransactionRepository.TYPE_EXPENSE));
        changeFilter(currentFilter);

        View addButton = findViewById(R.id.add_transaction_button);
        addButton.setEnabled(false);
        addButton.setOnClickListener(view -> openEditor(null));

        requestUnlock(this::initializeStorage);
    }

    private void initializeStorage() {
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
                    viewModel = new ViewModelProvider(this, factory)
                            .get(TransactionViewModel.class);
                    findViewById(R.id.add_transaction_button).setEnabled(true);
                    observeTransactions();
                    changeFilter(currentFilter);
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Transaction storage could not be initialized.", exception);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    TextView error = findViewById(R.id.transactions_error);
                    error.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void observeTransactions() {
        viewModel.getTransactions().observe(this, this::renderTransactions);
        viewModel.getOperationResult().observe(this, result -> {
            if (result == null) {
                return;
            }
            if (result.successful) {
                int message = result.operationType == OperationType.DELETE
                        ? R.string.transaction_deleted
                        : R.string.transaction_update;
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.transaction_error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void changeFilter(String filterType) {
        currentFilter = filterType;
        if (viewModel != null) {
            viewModel.setFilterType(filterType);
        }
        styleFilter(allFilter, TransactionRepository.TYPE_ALL.equals(filterType));
        styleFilter(incomeFilter, TransactionRepository.TYPE_INCOME.equals(filterType));
        styleFilter(expenseFilter, TransactionRepository.TYPE_EXPENSE.equals(filterType));
    }

    private void styleFilter(MaterialButton button, boolean selected) {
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

    private void renderTransactions(List<TransactionListItem> items) {
        transactionsList.removeAllViews();
        emptyState.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        for (TransactionListItem item : items) {
            transactionsList.addView(createTransactionCard(item));
        }
    }

    private MaterialCardView createTransactionCard(TransactionListItem item) {
        TransactionEntity transaction = item.transaction;
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(15), dp(14), dp(15), dp(12));
        card.addView(content);

        String title = transaction.description == null || transaction.description.trim().isEmpty()
                ? (item.categoryName == null
                        ? getString(R.string.transaction_type_transfer)
                        : item.categoryName)
                : transaction.description.trim();
        String detail;
        if (TransactionRepository.TYPE_TRANSFER_OUT.equals(transaction.transactionType)) {
            detail = item.accountName + " \u2192 " + item.relatedAccountName;
        } else {
            detail = (item.categoryName == null ? "" : item.categoryName + " \u00B7 ")
                    + item.accountName;
        }

        String amountText;
        int amountColor;
        int markerBackground;
        String marker;
        if (TransactionRepository.TYPE_INCOME.equals(transaction.transactionType)
                || TransactionRepository.TYPE_TRANSFER_IN.equals(transaction.transactionType)) {
            amountText = "+ " + Money.formatCedis(transaction.amountPesewas);
            amountColor = getColor(R.color.ui_287a42);
            markerBackground = getColor(R.color.ui_e7f2e9);
            marker = "+";
        } else if (TransactionRepository.TYPE_EXPENSE.equals(transaction.transactionType)) {
            amountText = "- " + Money.formatCedis(transaction.amountPesewas);
            amountColor = getColor(R.color.ui_b42b2b);
            markerBackground = getColor(R.color.ui_f8eae8);
            marker = "-";
        } else {
            amountText = Money.formatCedis(transaction.amountPesewas);
            amountColor = getColor(R.color.ui_704900);
            markerBackground = getColor(R.color.ui_ffffff);
            marker = "\u2194";
        }

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(android.view.Gravity.CENTER_VERTICAL);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(heading);

        TextView typeMarker = new TextView(this);
        typeMarker.setBackgroundResource(R.drawable.transaction_marker_background);
        typeMarker.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                markerBackground));
        typeMarker.setGravity(android.view.Gravity.CENTER);
        typeMarker.setText(marker);
        typeMarker.setTextColor(amountColor);
        typeMarker.setTextSize(18);
        typeMarker.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.addView(typeMarker, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout titleAndDetail = new LinearLayout(this);
        titleAndDetail.setOrientation(LinearLayout.VERTICAL);
        titleAndDetail.setPadding(dp(11), 0, dp(8), 0);
        heading.addView(titleAndDetail, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1));

        TextView description = new TextView(this);
        description.setEllipsize(android.text.TextUtils.TruncateAt.END);
        description.setMaxLines(2);
        description.setText(title);
        description.setTextColor(getColor(R.color.ui_20252b));
        description.setTextSize(16);
        description.setTypeface(null, android.graphics.Typeface.BOLD);
        titleAndDetail.addView(description);

        TextView accountAndCategory = new TextView(this);
        accountAndCategory.setEllipsize(android.text.TextUtils.TruncateAt.END);
        accountAndCategory.setMaxLines(1);
        accountAndCategory.setText(detail);
        accountAndCategory.setTextColor(getColor(R.color.ui_77716a));
        accountAndCategory.setTextSize(16);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(3);
        titleAndDetail.addView(accountAndCategory, detailParams);

        TextView amount = new TextView(this);
        amount.setText(amountText);
        amount.setTextColor(amountColor);
        amount.setGravity(android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL);
        amount.setTextSize(16);
        amount.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.addView(amount);

        View divider = new View(this);
        divider.setBackgroundColor(getColor(R.color.ui_efe9dd));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1));
        dividerParams.topMargin = dp(12);
        content.addView(divider, dividerParams);

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(android.view.Gravity.CENTER_VERTICAL);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(9);
        content.addView(footer, footerParams);

        TextView date = new TextView(this);
        date.setText(DateFormat.getDateInstance(DateFormat.MEDIUM)
                .format(new Date(transaction.transactionDate)));
        date.setTextColor(getColor(R.color.ui_77716a));
        date.setTextSize(16);
        footer.addView(date, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        footer.addView(actions);

        MaterialButton edit = createActionButton(
                R.string.transaction_edit,
                getColor(R.color.ui_ffffff));
        edit.setOnClickListener(view -> openEditor(transaction.id));
        actions.addView(edit, compactButtonParams());

        MaterialButton delete = createActionButton(R.string.transaction_delete, getColor(R.color.ui_faefed));
        delete.setTextColor(getColor(R.color.ui_8a3d35));
        delete.setOnClickListener(view -> confirmDelete(transaction));
        LinearLayout.LayoutParams deleteParams = compactButtonParams();
        deleteParams.leftMargin = dp(8);
        actions.addView(delete, deleteParams);
        return card;
    }

    private MaterialButton createActionButton(int textResource, int tint) {
        MaterialButton button = new MaterialButton(this);
        button.setText(textResource);
        button.setTextColor(getColor(R.color.ui_4a3a1a));
        button.setTextSize(16);
        button.setMinHeight(dp(36));
        button.setMinWidth(dp(56));
        button.setPadding(dp(9), 0, dp(9), 0);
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

    private LinearLayout.LayoutParams compactButtonParams() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void openEditor(@Nullable Long transactionId) {
        Intent intent = new Intent(this, TransactionEditorActivity.class);
        if (transactionId != null) {
            intent.putExtra(EXTRA_TRANSACTION_ID, transactionId);
        }
        startActivity(intent);
    }

    private void confirmDelete(TransactionEntity transaction) {
        boolean isTransfer = transaction.transferGroupId != null;
        new AlertDialog.Builder(this)
                .setTitle(R.string.transaction_delete_title)
                .setMessage(isTransfer
                        ? R.string.transaction_delete_transfer_message
                        : R.string.transaction_delete_message)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.transaction_delete, (dialog, which) ->
                        viewModel.delete(transaction.id))
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        storageExecutor.shutdown();
        super.onDestroy();
    }
}
