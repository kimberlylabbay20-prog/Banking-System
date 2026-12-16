package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerAccount;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies transfer form validation before any request is submitted. The
 * backend still performs the authoritative validation and money movement.
 */
class TransferInputTest {

    @Test
    void validInputNormalizesAccountNumberAndAmount() {
        CustomerAccount source = account("ACTIVE", "KB100000000001");

        TransferInput input = TransferInput.validate(
                source, "  kb100000000002  ", "100", "  rent share  ");

        assertEquals(source, input.source());
        assertEquals("KB100000000002", input.destinationAccountNumber());
        assertEquals(new BigDecimal("100.00"), input.amount());
        assertEquals(2, input.amount().scale());
        assertEquals("rent share", input.description());
    }

    @Test
    void blankDescriptionBecomesNull() {
        TransferInput input = TransferInput.validate(
                account("ACTIVE", "KB100000000001"), "KB100000000002", "10.00", "   ");

        assertEquals(null, input.description());
    }

    @Test
    void sourceIsRequired() {
        assertMessage("Select a source account.",
                () -> TransferInput.validate(null, "KB100000000002", "10.00", null));
    }

    @Test
    void nonActiveSourceIsRejected() {
        assertMessage("The selected source account is not active.",
                () -> TransferInput.validate(account("FROZEN", "KB100000000001"),
                        "KB100000000002", "10.00", null));
        assertMessage("The selected source account is not active.",
                () -> TransferInput.validate(account("CLOSED", "KB100000000001"),
                        "KB100000000002", "10.00", null));
    }

    @Test
    void sourceWithoutAccountNumberIsRejected() {
        assertMessage("Select a valid source account.",
                () -> TransferInput.validate(account("ACTIVE", null),
                        "KB100000000002", "10.00", null));
    }

    @Test
    void destinationIsRequired() {
        assertMessage("Enter a destination account number.",
                () -> TransferInput.validate(account("ACTIVE", "KB100000000001"),
                        "   ", "10.00", null));
    }

    @Test
    void destinationMustMatchBackendAccountNumberFormat() {
        assertMessage("Enter a valid MERIDIAN account number (KB followed by 12 digits).",
                () -> TransferInput.validate(account("ACTIVE", "KB100000000001"),
                        "12345", "10.00", null));
        assertMessage("Enter a valid MERIDIAN account number (KB followed by 12 digits).",
                () -> TransferInput.validate(account("ACTIVE", "KB100000000001"),
                        "KB123", "10.00", null));
        assertMessage("Enter a valid MERIDIAN account number (KB followed by 12 digits).",
                () -> TransferInput.validate(account("ACTIVE", "KB100000000001"),
                        "KBABCDEFGHIJKL", "10.00", null));
    }

    @Test
    void sourceAndDestinationMustDiffer() {
        assertMessage("Source and destination accounts must be different.",
                () -> TransferInput.validate(account("ACTIVE", "KB100000000001"),
                        " kb100000000001 ", "10.00", null));
    }

    @Test
    void amountMustBePresentAndPositive() {
        CustomerAccount source = account("ACTIVE", "KB100000000001");

        assertMessage("Enter an amount.",
                () -> TransferInput.validate(source, "KB100000000002", "  ", null));
        assertMessage("Amount must be greater than zero.",
                () -> TransferInput.validate(source, "KB100000000002", "0", null));
        assertMessage("Amount must be greater than zero.",
                () -> TransferInput.validate(source, "KB100000000002", "-1.00", null));
    }

    @Test
    void amountAndDescriptionLimitsAreEnforced() {
        CustomerAccount source = account("ACTIVE", "KB100000000001");

        assertMessage("Use at most two decimal places.",
                () -> TransferInput.validate(source, "KB100000000002", "1.234", null));
        assertMessage("Description must be 255 characters or fewer.",
                () -> TransferInput.validate(source, "KB100000000002", "10.00",
                        "x".repeat(256)));
    }

    private static void assertMessage(String expected, Runnable action) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, action::run);
        assertEquals(expected, error.getMessage());
    }

    private CustomerAccount account(String status, String number) {
        CustomerAccount account = new CustomerAccount();
        account.setId(1L);
        account.setAccountNumber(number);
        account.setAccountType("SAVINGS");
        account.setBalance(new BigDecimal("500.00"));
        account.setStatus(status);
        return account;
    }
}
