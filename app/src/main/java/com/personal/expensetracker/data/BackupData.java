package com.personal.expensetracker.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class BackupData {
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_ROWS_PER_TABLE = 250_000;

    final List<AccountEntity> accounts;
    final List<CategoryEntity> categories;
    final List<TransactionEntity> transactions;
    final List<BudgetEntity> budgets;
    final List<SavingsGoalEntity> savingsGoals;
    final List<SavingsContributionEntity> savingsContributions;
    final List<SmsSenderEntity> smsSenders;
    final UserProfileEntity profile;

    BackupData(
            List<AccountEntity> accounts,
            List<CategoryEntity> categories,
            List<TransactionEntity> transactions,
            List<BudgetEntity> budgets,
            List<SavingsGoalEntity> savingsGoals,
            List<SavingsContributionEntity> savingsContributions,
            List<SmsSenderEntity> smsSenders,
            UserProfileEntity profile) {
        this.accounts = immutableCopy(accounts);
        this.categories = immutableCopy(categories);
        this.transactions = immutableCopy(transactions);
        this.budgets = immutableCopy(budgets);
        this.savingsGoals = immutableCopy(savingsGoals);
        this.savingsContributions = immutableCopy(savingsContributions);
        this.smsSenders = immutableCopy(smsSenders);
        this.profile = profile;
    }

    byte[] toJsonBytes() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("formatVersion", FORMAT_VERSION);
        root.put("accounts", accountsToJson(accounts));
        root.put("categories", categoriesToJson(categories));
        root.put("transactions", transactionsToJson(transactions));
        root.put("budgets", budgetsToJson(budgets));
        root.put("savingsGoals", savingsGoalsToJson(savingsGoals));
        root.put("savingsContributions", savingsContributionsToJson(savingsContributions));
        root.put("smsSenders", smsSendersToJson(smsSenders));
        root.put("profile", profile == null ? JSONObject.NULL : profileToJson(profile));
        return root.toString().getBytes(StandardCharsets.UTF_8);
    }

    static BackupData fromJsonBytes(byte[] bytes) throws JSONException {
        JSONObject root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        if (root.getInt("formatVersion") != FORMAT_VERSION) {
            throw new JSONException("Unsupported backup data version.");
        }
        BackupData data = new BackupData(
                accountsFromJson(root.getJSONArray("accounts")),
                categoriesFromJson(root.getJSONArray("categories")),
                transactionsFromJson(root.getJSONArray("transactions")),
                budgetsFromJson(root.getJSONArray("budgets")),
                savingsGoalsFromJson(root.getJSONArray("savingsGoals")),
                savingsContributionsFromJson(root.getJSONArray("savingsContributions")),
                smsSendersFromJson(root.getJSONArray("smsSenders")),
                profileFromRoot(root));
        data.validateReferences();
        return data;
    }

    int totalRows() {
        return accounts.size()
                + categories.size()
                + transactions.size()
                + budgets.size()
                + savingsGoals.size()
                + savingsContributions.size()
                + smsSenders.size()
                + (profile == null ? 0 : 1);
    }

    private void validateReferences() throws JSONException {
        Set<Long> accountIds = new HashSet<>();
        for (AccountEntity account : accounts) {
            addUniqueId(accountIds, account.id);
        }

        Set<Long> categoryIds = new HashSet<>();
        Set<String> categoryKeys = new HashSet<>();
        for (CategoryEntity category : categories) {
            addUniqueId(categoryIds, category.id);
            String categoryKey = category.categoryType.length()
                    + ":" + category.categoryType + category.categoryName;
            if (!categoryKeys.add(categoryKey)) {
                throw new JSONException("Backup contains duplicate categories.");
            }
        }

        Set<Long> transactionIds = new HashSet<>();
        for (TransactionEntity transaction : transactions) {
            addUniqueId(transactionIds, transaction.id);
            requireReference(accountIds, transaction.accountId);
            if (transaction.relatedAccountId != null) {
                requireReference(accountIds, transaction.relatedAccountId);
            }
            if (transaction.categoryId != null) {
                requireReference(categoryIds, transaction.categoryId);
            }
        }

        for (TransactionEntity transaction : transactions) {
            if (transaction.reversedTransactionId != null) {
                requireReference(transactionIds, transaction.reversedTransactionId);
            }
        }
        Set<Long> budgetIds = new HashSet<>();
        Set<Long> budgetCategoryIds = new HashSet<>();
        for (BudgetEntity budget : budgets) {
            addUniqueId(budgetIds, budget.id);
            requireReference(categoryIds, budget.categoryId);
            if (!budgetCategoryIds.add(budget.categoryId)) {
                throw new JSONException("Backup contains duplicate category budgets.");
            }
        }

        Set<Long> goalIds = new HashSet<>();
        for (SavingsGoalEntity goal : savingsGoals) {
            addUniqueId(goalIds, goal.id);
        }
        Set<Long> contributionIds = new HashSet<>();
        for (SavingsContributionEntity contribution : savingsContributions) {
            addUniqueId(contributionIds, contribution.id);
            requireReference(goalIds, contribution.goalId);
        }

        Set<Long> senderIds = new HashSet<>();
        Set<String> normalizedSenders = new HashSet<>();
        for (SmsSenderEntity sender : smsSenders) {
            addUniqueId(senderIds, sender.id);
            if (!normalizedSenders.add(sender.normalizedSender)) {
                throw new JSONException("Backup contains duplicate approved senders.");
            }
        }
        if (profile != null && profile.id != 1) {
            throw new JSONException("Backup contains an invalid profile record.");
        }
    }

    private static void addUniqueId(Set<Long> ids, long id) throws JSONException {
        if (!ids.add(id)) {
            throw new JSONException("Backup contains duplicate record identifiers.");
        }
    }

    private static void requireReference(Set<Long> ids, long id) throws JSONException {
        if (!ids.contains(id)) {
            throw new JSONException("Backup contains a broken record reference.");
        }
    }

    private static JSONArray accountsToJson(List<AccountEntity> rows) throws JSONException {
        JSONArray array = new JSONArray();
        for (AccountEntity row : rows) {
            JSONObject item = new JSONObject();
            item.put("id", row.id);
            item.put("accountName", row.accountName);
            item.put("accountType", row.accountType);
            putNullable(item, "provider", row.provider);
            item.put("openingBalancePesewas", row.openingBalancePesewas);
            item.put("currency", row.currency);
            item.put("createdAt", row.createdAt);
            item.put("archived", row.archived);
            array.put(item);
        }
        return array;
    }

    private static JSONArray categoriesToJson(List<CategoryEntity> rows) throws JSONException {
        JSONArray array = new JSONArray();
        for (CategoryEntity row : rows) {
            JSONObject item = new JSONObject();
            item.put("id", row.id);
            item.put("categoryName", row.categoryName);
            item.put("categoryType", row.categoryType);
            putNullable(item, "icon", row.icon);
            item.put("isDefault", row.isDefault);
            array.put(item);
        }
        return array;
    }

    private static JSONArray transactionsToJson(List<TransactionEntity> rows)
            throws JSONException {
        JSONArray array = new JSONArray();
        for (TransactionEntity row : rows) {
            JSONObject item = new JSONObject();
            item.put("id", row.id);
            item.put("accountId", row.accountId);
            putNullable(item, "categoryId", row.categoryId);
            item.put("transactionType", row.transactionType);
            item.put("amountPesewas", row.amountPesewas);
            putNullable(item, "description", row.description);
            item.put("transactionDate", row.transactionDate);
            putNullable(item, "reference", row.reference);
            item.put("source", row.source);
            putNullable(item, "transferGroupId", row.transferGroupId);
            putNullable(item, "relatedAccountId", row.relatedAccountId);
            putNullable(item, "reversedTransactionId", row.reversedTransactionId);
            item.put("status", row.status);
            item.put("createdAt", row.createdAt);
            item.put("updatedAt", row.updatedAt);
            array.put(item);
        }
        return array;
    }

    private static JSONArray budgetsToJson(List<BudgetEntity> rows) throws JSONException {
        JSONArray array = new JSONArray();
        for (BudgetEntity row : rows) {
            JSONObject item = new JSONObject();
            item.put("id", row.id);
            item.put("categoryId", row.categoryId);
            item.put("limitPesewas", row.limitPesewas);
            item.put("createdAt", row.createdAt);
            item.put("updatedAt", row.updatedAt);
            array.put(item);
        }
        return array;
    }

    private static JSONArray savingsGoalsToJson(List<SavingsGoalEntity> rows)
            throws JSONException {
        JSONArray array = new JSONArray();
        for (SavingsGoalEntity row : rows) {
            JSONObject item = new JSONObject();
            item.put("id", row.id);
            item.put("goalName", row.goalName);
            item.put("targetPesewas", row.targetPesewas);
            item.put("createdAt", row.createdAt);
            item.put("updatedAt", row.updatedAt);
            array.put(item);
        }
        return array;
    }

    private static JSONArray savingsContributionsToJson(List<SavingsContributionEntity> rows)
            throws JSONException {
        JSONArray array = new JSONArray();
        for (SavingsContributionEntity row : rows) {
            JSONObject item = new JSONObject();
            item.put("id", row.id);
            item.put("goalId", row.goalId);
            item.put("amountPesewas", row.amountPesewas);
            putNullable(item, "note", row.note);
            item.put("contributionDate", row.contributionDate);
            item.put("createdAt", row.createdAt);
            array.put(item);
        }
        return array;
    }

    private static JSONArray smsSendersToJson(List<SmsSenderEntity> rows) throws JSONException {
        JSONArray array = new JSONArray();
        for (SmsSenderEntity row : rows) {
            JSONObject item = new JSONObject();
            item.put("id", row.id);
            item.put("senderAddress", row.senderAddress);
            item.put("normalizedSender", row.normalizedSender);
            item.put("createdAt", row.createdAt);
            array.put(item);
        }
        return array;
    }

    private static JSONObject profileToJson(UserProfileEntity profile) throws JSONException {
        JSONObject item = new JSONObject();
        item.put("id", profile.id);
        item.put("displayName", profile.displayName);
        item.put("phoneNumber", profile.phoneNumber);
        item.put("updatedAt", profile.updatedAt);
        return item;
    }

    private static List<AccountEntity> accountsFromJson(JSONArray array) throws JSONException {
        checkRowCount(array);
        List<AccountEntity> rows = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            AccountEntity row = new AccountEntity(
                    requiredString(item, "accountName"),
                    requiredString(item, "accountType"),
                    nullableString(item, "provider"),
                    item.getLong("openingBalancePesewas"),
                    requiredString(item, "currency"),
                    item.getLong("createdAt"),
                    item.getBoolean("archived"));
            row.id = positiveId(item, "id");
            rows.add(row);
        }
        return rows;
    }

    private static List<CategoryEntity> categoriesFromJson(JSONArray array) throws JSONException {
        checkRowCount(array);
        List<CategoryEntity> rows = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            CategoryEntity row = new CategoryEntity(
                    requiredString(item, "categoryName"),
                    requiredString(item, "categoryType"),
                    nullableString(item, "icon"),
                    item.getBoolean("isDefault"));
            row.id = positiveId(item, "id");
            rows.add(row);
        }
        return rows;
    }

    private static List<TransactionEntity> transactionsFromJson(JSONArray array)
            throws JSONException {
        checkRowCount(array);
        List<TransactionEntity> rows = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            TransactionEntity row = new TransactionEntity(
                    item.getLong("accountId"),
                    nullableLong(item, "categoryId"),
                    requiredString(item, "transactionType"),
                    item.getLong("amountPesewas"),
                    nullableString(item, "description"),
                    item.getLong("transactionDate"),
                    nullableString(item, "reference"),
                    requiredString(item, "source"),
                    nullableString(item, "transferGroupId"),
                    nullableLong(item, "relatedAccountId"),
                    nullableLong(item, "reversedTransactionId"),
                    requiredString(item, "status"),
                    item.getLong("createdAt"),
                    item.getLong("updatedAt"));
            row.id = positiveId(item, "id");
            rows.add(row);
        }
        return rows;
    }

    private static List<BudgetEntity> budgetsFromJson(JSONArray array) throws JSONException {
        checkRowCount(array);
        List<BudgetEntity> rows = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            BudgetEntity row = new BudgetEntity(
                    item.getLong("categoryId"),
                    item.getLong("limitPesewas"),
                    item.getLong("createdAt"),
                    item.getLong("updatedAt"));
            row.id = positiveId(item, "id");
            rows.add(row);
        }
        return rows;
    }

    private static List<SavingsGoalEntity> savingsGoalsFromJson(JSONArray array)
            throws JSONException {
        checkRowCount(array);
        List<SavingsGoalEntity> rows = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            SavingsGoalEntity row = new SavingsGoalEntity(
                    requiredString(item, "goalName"),
                    item.getLong("targetPesewas"),
                    item.getLong("createdAt"),
                    item.getLong("updatedAt"));
            row.id = positiveId(item, "id");
            rows.add(row);
        }
        return rows;
    }

    private static List<SavingsContributionEntity> savingsContributionsFromJson(JSONArray array)
            throws JSONException {
        checkRowCount(array);
        List<SavingsContributionEntity> rows = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            SavingsContributionEntity row = new SavingsContributionEntity(
                    item.getLong("goalId"),
                    item.getLong("amountPesewas"),
                    nullableString(item, "note"),
                    item.getLong("contributionDate"),
                    item.getLong("createdAt"));
            row.id = positiveId(item, "id");
            rows.add(row);
        }
        return rows;
    }

    private static List<SmsSenderEntity> smsSendersFromJson(JSONArray array) throws JSONException {
        checkRowCount(array);
        List<SmsSenderEntity> rows = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            SmsSenderEntity row = new SmsSenderEntity(
                    requiredString(item, "senderAddress"),
                    requiredString(item, "normalizedSender"),
                    item.getLong("createdAt"));
            row.id = positiveId(item, "id");
            rows.add(row);
        }
        return rows;
    }

    private static UserProfileEntity profileFromJson(JSONObject item) throws JSONException {
        return new UserProfileEntity(
                positiveId(item, "id"),
                requiredString(item, "displayName"),
                item.isNull("phoneNumber") ? "" : item.getString("phoneNumber"),
                item.getLong("updatedAt"));
    }

    private static UserProfileEntity profileFromRoot(JSONObject root) throws JSONException {
        return root.has("profile") && !root.isNull("profile")
                ? profileFromJson(root.getJSONObject("profile"))
                : null;
    }

    private static void putNullable(JSONObject object, String key, Object value)
            throws JSONException {
        object.put(key, value == null ? JSONObject.NULL : value);
    }

    private static String requiredString(JSONObject object, String key) throws JSONException {
        String value = object.getString(key);
        if (value.trim().isEmpty()) {
            throw new JSONException("Backup contains an empty required value.");
        }
        return value;
    }

    private static String nullableString(JSONObject object, String key) throws JSONException {
        return object.isNull(key) ? null : object.getString(key);
    }

    private static Long nullableLong(JSONObject object, String key) throws JSONException {
        return object.isNull(key) ? null : object.getLong(key);
    }

    private static long positiveId(JSONObject object, String key) throws JSONException {
        long id = object.getLong(key);
        if (id <= 0) {
            throw new JSONException("Backup contains an invalid record identifier.");
        }
        return id;
    }

    private static void checkRowCount(JSONArray array) throws JSONException {
        if (array.length() > MAX_ROWS_PER_TABLE) {
            throw new JSONException("Backup contains too many records.");
        }
    }

    private static <T> List<T> immutableCopy(List<T> rows) {
        return Collections.unmodifiableList(new ArrayList<>(rows));
    }
}
