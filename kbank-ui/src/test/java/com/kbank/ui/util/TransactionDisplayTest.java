package com.kbank.ui.util;

import com.kbank.ui.model.AdminTransaction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the read-only display rules for the four real backend transaction
 * types and the honest handling of unknown or missing values.
 */
class TransactionDisplayTest {

    @Test
    void labelsAllBackendTransactionTypes() {
        assertEquals("Deposit", TransactionDisplay.typeLabel("DEPOSIT"));
        assertEquals("Withdrawal", TransactionDisplay.typeLabel("WITHDRAWAL"));
        assertEquals("Transfer In", TransactionDisplay.typeLabel("TRANSFER_IN"));
        assertEquals("Transfer Out", TransactionDisplay.typeLabel("TRANSFER_OUT"));
    }

    @Test
    void typeLabelsAreCaseAndWhitespaceInsensitive() {
        assertEquals("Deposit", TransactionDisplay.typeLabel(" deposit "));
        assertEquals("Transfer In", TransactionDisplay.typeLabel("transfer_in"));
    }

    @Test
    void missingTypeIsHonestAndUnknownTypeIsPreserved() {
        assertEquals("—", TransactionDisplay.typeLabel(null));
        assertEquals("—", TransactionDisplay.typeLabel("   "));
        assertEquals("SOMETHING_NEW", TransactionDisplay.typeLabel(" SOMETHING_NEW "));
    }

    @Test
    void creditAndDebitClassificationMatchesTheBackend() {
        assertTrue(TransactionDisplay.isCredit("DEPOSIT"));
        assertTrue(TransactionDisplay.isCredit("TRANSFER_IN"));
        assertFalse(TransactionDisplay.isCredit("WITHDRAWAL"));
        assertFalse(TransactionDisplay.isCredit(null));

        assertTrue(TransactionDisplay.isDebit("WITHDRAWAL"));
        assertTrue(TransactionDisplay.isDebit("TRANSFER_OUT"));
        assertFalse(TransactionDisplay.isDebit("DEPOSIT"));
        assertFalse(TransactionDisplay.isDebit(null));
    }

    @Test
    void amountsUsePhpFormattingWithDirectionSign() {
        assertEquals("PHP +250.00", TransactionDisplay.amountText(transaction("DEPOSIT", "250.00")));
        assertEquals("PHP +100.00", TransactionDisplay.amountText(transaction("TRANSFER_IN", "100.00")));
        assertEquals("PHP -50.00", TransactionDisplay.amountText(transaction("WITHDRAWAL", "50.00")));
        assertEquals("PHP -75.00", TransactionDisplay.amountText(transaction("TRANSFER_OUT", "75.00")));
    }

    @Test
    void amountsAreGroupedAndScaledConsistently() {
        assertEquals("PHP +1,234.50", TransactionDisplay.amountText(transaction("DEPOSIT", "1234.5")));
    }

    @Test
    void missingAmountIsNotTreatedAsZero() {
        assertEquals("—", TransactionDisplay.amountText(transaction("DEPOSIT", null)));
        assertEquals("—", TransactionDisplay.amountText(null));
    }

    @Test
    void unknownTypeKeepsUnsignedAmount() {
        assertEquals("PHP 100.00", TransactionDisplay.amountText(transaction("SOMETHING_NEW", "100.00")));
    }

    @Test
    void descriptionIsSafeWhenMissing() {
        assertEquals("paycheck", TransactionDisplay.descriptionText(transaction("DEPOSIT", "1.00")));
        assertEquals("—", TransactionDisplay.descriptionText(null));

        AdminTransaction blank = transaction("DEPOSIT", "1.00");
        blank.setDescription("   ");
        assertEquals("—", TransactionDisplay.descriptionText(blank));
    }

    private AdminTransaction transaction(String type, String amount) {
        AdminTransaction transaction = new AdminTransaction();
        transaction.setId(1L);
        transaction.setReferenceNumber("REF-1");
        transaction.setAccountId(5L);
        transaction.setTransactionType(type);
        transaction.setAmount(amount == null ? null : new BigDecimal(amount));
        transaction.setBalanceBefore(new BigDecimal("0.00"));
        transaction.setBalanceAfter(new BigDecimal("250.00"));
        transaction.setDescription("paycheck");
        transaction.setCreatedAt(OffsetDateTime.parse("2026-09-23T19:33:40+08:00"));
        return transaction;
    }
}
