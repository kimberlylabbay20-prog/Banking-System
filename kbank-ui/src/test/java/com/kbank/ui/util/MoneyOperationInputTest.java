package com.kbank.ui.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies client-side money validation mirrors the backend request rules.
 */
class MoneyOperationInputTest {

    @Test
    void validWholeAmountIsNormalizedToTwoDecimalPlaces() {
        MoneyOperationInput input = MoneyOperationInput.parse("100", "  paycheck  ");

        assertEquals(new BigDecimal("100.00"), input.amount());
        assertEquals(2, input.amount().scale());
        assertEquals("paycheck", input.description());
    }

    @Test
    void validDecimalAndSmallestAmountAreAccepted() {
        assertEquals(new BigDecimal("12.34"),
                MoneyOperationInput.parse("12.34", null).amount());
        assertEquals(new BigDecimal("0.01"),
                MoneyOperationInput.parse("0.01", null).amount());
    }

    @Test
    void maximumBackendAmountIsAccepted() {
        MoneyOperationInput input =
                MoneyOperationInput.parse("99999999999999999.99", null);

        assertEquals(MoneyOperationInput.MAX_AMOUNT, input.amount());
    }

    @Test
    void blankAmountIsRejected() {
        assertMessage("Enter an amount.", () -> MoneyOperationInput.parse(null, null));
        assertMessage("Enter an amount.", () -> MoneyOperationInput.parse("   ", null));
    }

    @Test
    void nonNumericAmountIsRejected() {
        assertMessage("Enter a valid amount, for example 100.00.",
                () -> MoneyOperationInput.parse("abc", null));
        assertMessage("Enter a valid amount, for example 100.00.",
                () -> MoneyOperationInput.parse("1,000.00", null));
    }

    @Test
    void zeroAndNegativeAmountsAreRejected() {
        assertMessage("Amount must be greater than zero.",
                () -> MoneyOperationInput.parse("0", null));
        assertMessage("Amount must be greater than zero.",
                () -> MoneyOperationInput.parse("0.00", null));
        assertMessage("Amount must be greater than zero.",
                () -> MoneyOperationInput.parse("-5.00", null));
    }

    @Test
    void moreThanTwoDecimalPlacesIsRejected() {
        assertMessage("Use at most two decimal places.",
                () -> MoneyOperationInput.parse("1.234", null));
    }

    @Test
    void amountAboveBackendMaximumIsRejected() {
        assertMessage("Amount is too large.",
                () -> MoneyOperationInput.parse("100000000000000000.00", null));
    }

    @Test
    void blankDescriptionBecomesNull() {
        assertNull(MoneyOperationInput.parse("10.00", "   ").description());
        assertNull(MoneyOperationInput.parse("10.00", null).description());
    }

    @Test
    void overlongDescriptionIsRejected() {
        String tooLong = "x".repeat(MoneyOperationInput.MAX_DESCRIPTION_LENGTH + 1);

        assertMessage("Description must be 255 characters or fewer.",
                () -> MoneyOperationInput.parse("10.00", tooLong));
    }

    @Test
    void maximumLengthDescriptionIsAccepted() {
        String maximum = "x".repeat(MoneyOperationInput.MAX_DESCRIPTION_LENGTH);

        assertEquals(maximum, MoneyOperationInput.parse("10.00", maximum).description());
    }

    private static void assertMessage(String expected, Runnable action) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, action::run);
        assertEquals(expected, error.getMessage());
    }
}
