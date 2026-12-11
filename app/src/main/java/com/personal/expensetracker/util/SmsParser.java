package com.personal.expensetracker.util;

import com.personal.expensetracker.data.TransactionRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SmsParser {
    private static final int MAX_MESSAGE_LENGTH = 8192;
    private static final Pattern CURRENCY_AMOUNT = Pattern.compile(
            "(?i)(?:GHS|GHC|GH\\s*[\\u20B5\\u00A2])\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)");

    private SmsParser() {
    }

    public static ParsedMessage parse(String sender, String body, long receivedAt) {
        if (sender == null
                || sender.trim().isEmpty()
                || body == null
                || body.length() > MAX_MESSAGE_LENGTH) {
            return null;
        }

        Matcher amountMatcher = CURRENCY_AMOUNT.matcher(body);
        if (!amountMatcher.find()) {
            return null;
        }

        long amountPesewas;
        try {
            amountPesewas = Money.parsePesewas(amountMatcher.group(1).replace(",", ""));
        } catch (IllegalArgumentException exception) {
            return null;
        }
        if (amountPesewas <= 0) {
            return null;
        }

        String normalizedBody = body.toLowerCase(Locale.ROOT);
        String suggestedType = inferType(normalizedBody);
        if (suggestedType == null) {
            return null;
        }
        return new ParsedMessage(
                sender.trim(),
                amountPesewas,
                suggestedType,
                inferCategory(normalizedBody, suggestedType),
                receivedAt,
                fingerprint(sender, body, receivedAt));
    }

    public static String normalizeSender(String sender) {
        return sender == null ? "" : sender.trim().toUpperCase(Locale.ROOT);
    }

    private static String inferType(String text) {
        if (containsAny(text, "transfer", "sent to", "received from", "between accounts")) {
            return "TRANSFER";
        }
        boolean income = containsAny(
                text,
                "received",
                "credited",
                "deposit",
                "deposited",
                "cash in",
                "top up",
                "top-up",
                "salary");
        boolean expense = containsAny(
                text,
                "debited",
                "spent",
                "withdraw",
                "purchase",
                "cash out",
                "paid to",
                "paid for",
                "payment of",
                "payment to",
                "sent ");
        if (income == expense) {
            return null;
        }
        return income
                ? TransactionRepository.TYPE_INCOME
                : TransactionRepository.TYPE_EXPENSE;
    }

    private static String inferCategory(String text, String type) {
        if (TransactionRepository.TYPE_INCOME.equals(type)) {
            if (containsAny(text, "salary", "payroll")) {
                return "Salary";
            }
            if (containsAny(text, "freelance")) {
                return "Freelance";
            }
            if (containsAny(text, "allowance")) {
                return "Allowance";
            }
            if (containsAny(text, "gift")) {
                return "Gifts";
            }
            if (containsAny(text, "business")) {
                return "Business";
            }
            return null;
        }
        if (TransactionRepository.TYPE_EXPENSE.equals(type)) {
            if (containsAny(text, "food", "restaurant", "grocery", "groceries", "supermarket")) {
                return "Food";
            }
            if (containsAny(text, "fuel", "taxi", "uber", "bolt", "transport")) {
                return "Transportation";
            }
            if (containsAny(text, "airtime", "data bundle", "mobile data", "internet")) {
                return "Communication";
            }
            if (containsAny(text, "electricity", "water bill", "utility")) {
                return "Utilities";
            }
            if (containsAny(text, "school", "tuition", "education")) {
                return "Education";
            }
        }
        return null;
    }

    private static boolean containsAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (phrase.indexOf(' ') >= 0 || phrase.indexOf('-') >= 0) {
                if (text.contains(phrase)) {
                    return true;
                }
            } else if (Pattern.compile("\\b" + Pattern.quote(phrase) + "\\b")
                    .matcher(text)
                    .find()) {
                return true;
            }
        }
        return false;
    }

    private static String fingerprint(String sender, String body, long receivedAt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String input = normalizeSender(sender) + "\n" + receivedAt + "\n" + body;
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                result.append(String.format(Locale.ROOT, "%02x", value & 0xFF));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    public static final class ParsedMessage {
        public final String sender;
        public final long amountPesewas;
        public final String suggestedType;
        public final String suggestedCategory;
        public final long receivedAt;
        public final String fingerprint;

        private ParsedMessage(
                String sender,
                long amountPesewas,
                String suggestedType,
                String suggestedCategory,
                long receivedAt,
                String fingerprint) {
            this.sender = sender;
            this.amountPesewas = amountPesewas;
            this.suggestedType = suggestedType;
            this.suggestedCategory = suggestedCategory;
            this.receivedAt = receivedAt;
            this.fingerprint = fingerprint;
        }
    }
}
