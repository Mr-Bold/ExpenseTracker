package com.personal.expensetracker;

import org.junit.Test;

import static org.junit.Assert.*;

import com.personal.expensetracker.util.Money;

public class MoneyTest {
    @Test
    public void parsesAndFormatsPesewasWithoutFloatingPointRounding() {
        assertEquals(2550L, Money.parsePesewas("25.50"));
        assertEquals("GH\u20B5 25.50", Money.formatCedis(2550L));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsFractionsSmallerThanOnePesewa() {
        Money.parsePesewas("1.001");
    }

    @Test
    public void supportsNegativeBalancesWithoutRounding() {
        assertEquals(-1L, Money.parsePesewas("-0.01"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsScientificNotation() {
        Money.parsePesewas("1e3");
    }
}