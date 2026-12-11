package com.personal.expensetracker.ui;

import android.database.SQLException;
import android.content.res.ColorStateList;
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
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.personal.expensetracker.R;
import com.personal.expensetracker.data.AccountEntity;
import com.personal.expensetracker.data.AccountRepository;
import com.personal.expensetracker.data.AccountSummary;
import com.personal.expensetracker.data.AppDatabase;
import com.personal.expensetracker.SecureActivity;
import com.personal.expensetracker.util.Money;
import com.personal.expensetracker.ui.AccountsViewModel.OperationType;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AccountsActivity extends SecureActivity {
    private static final String TAG = "AccountsActivity";

    private final ExecutorService storageExecutor = Executors.newSingleThreadExecutor();
    private AccountsViewModel viewModel;
    private LinearLayout accountsList;
    private TextView emptyState;
    private TextView totalBalance;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_accounts);

        accountsList = findViewById(R.id.accounts_list);
        emptyState = findViewById(R.id.accounts_empty);
        totalBalance = findViewById(R.id.accounts_total_balance);
        ((TextView) findViewById(R.id.page_header_title)).setText(R.string.accounts_title);
        findViewById(R.id.page_back_button).setOnClickListener(view -> finish());
        findViewById(R.id.lock_timeout_button).setOnClickListener(
                view -> showLockTimeoutDialog());
        View addAccountButton = findViewById(R.id.add_account_button);
        addAccountButton.setEnabled(false);
        addAccountButton.setOnClickListener(
                view -> showAccountDialog(null));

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
                    AccountRepository repository = new AccountRepository(database.accountDao());
                    AccountsViewModelFactory factory = new AccountsViewModelFactory(repository);
                    viewModel = new ViewModelProvider(this, factory).get(AccountsViewModel.class);
                    findViewById(R.id.add_account_button).setEnabled(true);
                    observeAccounts();
                });
            } catch (GeneralSecurityException
                     | IOException
                     | SQLException
                     | IllegalStateException exception) {
                Log.e(TAG, "Secure account storage could not be initialized.", exception);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    findViewById(R.id.add_account_button).setEnabled(false);
                    TextView error = findViewById(R.id.accounts_error);
                    error.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        storageExecutor.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onAuthenticationCancelled() {
        finish();
    }

    private void showLockTimeoutDialog() {
        AppLockTimeoutDialog.show(this, () -> {
        });
    }

    private void observeAccounts() {
        viewModel.observeActiveAccountSummaries().observe(this, this::renderAccounts);
        viewModel.observeActiveCurrentBalancePesewas().observe(this, balance -> {
            long amount = balance == null ? 0 : balance;
            totalBalance.setText(Money.formatCedis(amount));
        });
        viewModel.getOperationResult().observe(this, result -> {
            if (result != null) {
                int message = !result.successful
                        ? R.string.account_operation_failed
                        : result.operationType == OperationType.SAVE
                                ? R.string.account_saved
                                : R.string.account_archived;
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void renderAccounts(List<AccountSummary> accounts) {
        accountsList.removeAllViews();
        emptyState.setVisibility(accounts.isEmpty() ? View.VISIBLE : View.GONE);
        TextView activeCount = findViewById(R.id.accounts_active_count);
        activeCount.setText(getResources().getQuantityString(
                R.plurals.accounts_active_count,
                accounts.size(),
                accounts.size()));
        for (AccountSummary account : accounts) {
            accountsList.addView(createAccountCard(account));
        }
    }

    private MaterialCardView createAccountCard(AccountSummary summary) {
        AccountEntity account = summary.account;
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(dp(4));
        card.setCardBackgroundColor(getColor(R.color.ui_ffffff));

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        String details = account.accountType;
        if (account.provider != null && !account.provider.trim().isEmpty()) {
            details += " · " + account.provider.trim();
        }

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(15), dp(16), dp(13));
        card.addView(content);

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(android.view.Gravity.CENTER_VERTICAL);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(heading);

        TextView accountMark = new TextView(this);
        accountMark.setBackgroundResource(R.drawable.account_icon_background);
        accountMark.setGravity(android.view.Gravity.CENTER);
        accountMark.setText(getAccountInitial(account.accountName));
        accountMark.setTextColor(getColor(R.color.ui_704900));
        accountMark.setTextSize(18);
        accountMark.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.addView(accountMark, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout accountInfo = new LinearLayout(this);
        accountInfo.setOrientation(LinearLayout.VERTICAL);
        accountInfo.setPadding(dp(12), 0, dp(8), 0);
        heading.addView(accountInfo, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1));

        TextView name = new TextView(this);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setMaxLines(2);
        name.setText(account.accountName);
        name.setTextColor(getColor(R.color.ui_20252b));
        name.setTextSize(16);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        accountInfo.addView(name);

        TextView type = new TextView(this);
        type.setText(details);
        type.setTextColor(getColor(R.color.ui_77716a));
        type.setTextSize(16);
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        typeParams.topMargin = dp(3);
        accountInfo.addView(type, typeParams);

        TextView balance = new TextView(this);
        balance.setText(Money.formatCedis(summary.currentBalancePesewas));
        balance.setGravity(android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL);
        balance.setTextColor(getColor(R.color.ui_20252b));
        balance.setTextSize(18);
        balance.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.addView(balance);

        View divider = new View(this);
        divider.setBackgroundColor(getColor(R.color.ui_efe9dd));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1));
        dividerParams.topMargin = dp(13);
        content.addView(divider, dividerParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(10);
        content.addView(actions, actionsParams);

        MaterialButton edit = createActionButton(
                R.string.account_edit,
                getColor(R.color.ui_ffffff));
        edit.setOnClickListener(view -> showAccountDialog(account));
        actions.addView(edit, weightedButtonParams());

        MaterialButton archive = createActionButton(R.string.account_archive, getColor(R.color.ui_faefed));
        archive.setTextColor(getColor(R.color.ui_8a3d35));
        archive.setOnClickListener(view -> confirmArchive(account));
        LinearLayout.LayoutParams archiveParams = weightedButtonParams();
        archiveParams.leftMargin = dp(8);
        actions.addView(archive, archiveParams);
        return card;
    }

    private String getAccountInitial(String accountName) {
        String normalizedName = accountName.trim();
        if (normalizedName.isEmpty()) {
            return "?";
        }
        int firstCodePoint = normalizedName.codePointAt(0);
        return new String(Character.toChars(firstCodePoint))
                .toUpperCase(java.util.Locale.getDefault());
    }

    private MaterialButton createActionButton(int textResource, int tint) {
        MaterialButton button = new MaterialButton(this);
        button.setText(textResource);
        button.setTextColor(getColor(R.color.ui_704900));
        button.setTextSize(16);
        button.setMinHeight(dp(42));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setCornerRadius(dp(12));
        button.setBackgroundTintList(ColorStateList.valueOf(tint));
        if (tint == getColor(R.color.ui_ffffff)) {
            button.setStrokeWidth(dp(1));
            button.setStrokeColor(ColorStateList.valueOf(getColor(R.color.ui_9a6e00)));
        }
        return button;
    }

    private LinearLayout.LayoutParams weightedButtonParams() {
        return new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1);
    }

    private void showAccountDialog(@Nullable AccountEntity existingAccount) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), 0);

        EditText nameInput = addTextField(
                form,
                R.string.account_name_hint,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

        TextView typeLabel = new TextView(this);
        typeLabel.setText(R.string.account_type_label);
        typeLabel.setTextColor(getColor(R.color.ui_444444));
        typeLabel.setTextSize(16);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(12);
        form.addView(typeLabel, labelParams);

        Spinner typeInput = new Spinner(this);
        ArrayAdapter<CharSequence> typeAdapter = ArrayAdapter.createFromResource(
                this,
                R.array.account_type_choices,
                android.R.layout.simple_spinner_item);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeInput.setAdapter(typeAdapter);
        form.addView(typeInput);

        EditText providerInput = addTextField(
                form,
                R.string.account_provider_hint,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText balanceInput = addTextField(
                form,
                R.string.account_opening_balance_hint,
                InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);

        if (existingAccount != null) {
            nameInput.setText(existingAccount.accountName);
            providerInput.setText(existingAccount.provider);
            balanceInput.setText(Money.formatAmount(existingAccount.openingBalancePesewas));
            int typePosition = typeAdapter.getPosition(existingAccount.accountType);
            if (typePosition >= 0) {
                typeInput.setSelection(typePosition);
            }
        } else {
            balanceInput.setText("0.00");
        }

        int title = existingAccount == null
                ? R.string.account_dialog_add_title
                : R.string.account_dialog_edit_title;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(form)
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> saveAccount(
                        dialog,
                        existingAccount,
                        nameInput,
                        typeInput,
                        providerInput,
                        balanceInput)));
        dialog.show();
    }

    private EditText addTextField(LinearLayout form, int hintResource, int inputType) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(inputType);
        field.setHint(hintResource);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        form.addView(field, params);
        return field;
    }

    private void saveAccount(
            AlertDialog dialog,
            @Nullable AccountEntity existingAccount,
            EditText nameInput,
            Spinner typeInput,
            EditText providerInput,
            EditText balanceInput) {
        String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            nameInput.setError(getString(R.string.account_name_required));
            return;
        }

        long openingBalance;
        try {
            openingBalance = Money.parsePesewas(balanceInput.getText().toString());
        } catch (IllegalArgumentException exception) {
            balanceInput.setError(exception.getMessage());
            return;
        }

        String provider = providerInput.getText().toString().trim();
        AccountEntity account = existingAccount == null
                ? new AccountEntity(
                        name,
                        typeInput.getSelectedItem().toString(),
                        provider.isEmpty() ? null : provider,
                        openingBalance,
                        "GHS",
                        System.currentTimeMillis(),
                        false)
                : existingAccount;
        account.accountName = name;
        account.accountType = typeInput.getSelectedItem().toString();
        account.provider = provider.isEmpty() ? null : provider;
        account.openingBalancePesewas = openingBalance;
        viewModel.save(account);
        dialog.dismiss();
    }

    private void confirmArchive(AccountEntity account) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.account_archive_title)
                .setMessage(getString(R.string.account_archive_message))
                .setNegativeButton(R.string.account_cancel, null)
                .setPositiveButton(R.string.account_archive, (dialog, which) ->
                        viewModel.archive(account.id))
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
