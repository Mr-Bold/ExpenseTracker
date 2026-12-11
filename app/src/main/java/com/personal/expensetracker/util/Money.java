package com.personal.expensetracker.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private Money() {
    }

    public static long parsePesewas(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter an amount.");
        }

        String normalized = value.trim();
        if (!normalized.matches("-?\\d+(\\.\\d{1,2})?")) {
            throw new IllegalArgumentException(
                    "Enter a valid amount with no more than two decimal places.");
        }

        try {
            BigDecimal amount = new BigDecimal(normalized);
            return amount.setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2)
                    .longValueExact();
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Enter a valid amount with no more than two decimal places.",
                    exception);
        }
    }

    public static String formatCedis(long pesewas) {
        return "GH\u20B5 " + formatAmount(pesewas);
    }

    public static String formatAmount(long pesewas) {
        return BigDecimal.valueOf(pesewas, 2)
                .setScale(2, RoundingMode.UNNECESSARY)
                .toPlainString();
    }
}
