package com.personal.expensetracker;

import com.personal.expensetracker.data.TransactionRepository;
import com.personal.expensetracker.util.SmsParser;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class SmsParserTest {
    @Test
    public void recognizesGhanaCediExpenseAndSuggestsCategory() {
        SmsParser.ParsedMessage message = SmsParser.parse(
                "MOMO",
                "Payment of GHS 1,250.50 for groceries was successful.",
                1000L);

        assertNotNull(message);
        assertEquals(125050L, message.amountPesewas);
        assertEquals(TransactionRepository.TYPE_EXPENSE, message.suggestedType);
        assertEquals("Food", message.suggestedCategory);
    }

    @Test
    public void recognizesIncomingCreditWithoutAssumingCategory() {
        SmsParser.ParsedMessage message = SmsParser.parse(
                "BANK",
                "Your account has been credited GH\u00A2 250.00.",
                1000L);

        assertNotNull(message);
        assertEquals(TransactionRepository.TYPE_INCOME, message.suggestedType);
        assertNull(message.suggestedCategory);
    }

    @Test
    public void marksTransfersForUserReviewInsteadOfTreatingThemAsExpenses() {
        SmsParser.ParsedMessage message = SmsParser.parse(
                "BANK",
                "Transfer of GHS 25.00 completed.",
                1000L);

        assertNotNull(message);
        assertEquals("TRANSFER", message.suggestedType);
    }

    @Test
    public void recognizesGhanaCediSymbolAndFuelCategory() {
        SmsParser.ParsedMessage message = SmsParser.parse(
                "MOMO",
                "You spent GH\u20B5 42.75 on fuel.",
                1000L);

        assertNotNull(message);
        assertEquals(4275L, message.amountPesewas);
        assertEquals(TransactionRepository.TYPE_EXPENSE, message.suggestedType);
        assertEquals("Transportation", message.suggestedCategory);
    }

    @Test
    public void ignoresMessagesWithoutCurrencyAndClearDirection() {
        assertNull(SmsParser.parse("BANK", "Your balance is 500.00", 1000L));
        assertNull(SmsParser.parse("BANK", "GHS 500.00 is your balance", 1000L));
    }
}
