package com.kbank.ui.util;

import com.kbank.ui.model.AdminTransaction;

import java.util.Locale;

/**
 * Read-only presentation rules for the customer transaction history.
 * <p>
 * The backend defines exactly four transaction types
 * ({@code DEPOSIT}, {@code WITHDRAWAL}, {@code TRANSFER_IN},
 * {@code TRANSFER_OUT}). This class only labels those values; it never invents
 * a type, status or amount. Any unrecognised backend type is displayed as
 * returned so the customer is never shown fabricated information.
 */
public final class TransactionDisplay {

    private TransactionDisplay() {
    }

    /**
     * Customer-facing label for a backend transaction type.
     */
    public static String typeLabel(String type) {
        String normalized = normalize(type);
        return switch (normalized) {
            case "" -> "—";
            case "DEPOSIT" -> "Deposit";
            case "WITHDRAWAL" -> "Withdrawal";
            case "TRANSFER_IN" -> "Transfer In";
            case "TRANSFER_OUT" -> "Transfer Out";
            default -> type == null ? "—" : type.trim();
        };
    }

    public static boolean isCredit(String type) {
        String normalized = normalize(type);
        return "DEPOSIT".equals(normalized) || "TRANSFER_IN".equals(normalized);
    }

    public static boolean isDebit(String type) {
        String normalized = normalize(type);
        return "WITHDRAWAL".equals(normalized) || "TRANSFER_OUT".equals(normalized);
    }

    /**
     * PHP amount with an explicit sign for known money movements. A null amount
     * stays honest as an em dash instead of being treated as zero.
     */
    public static String amountText(AdminTransaction transaction) {
        if (transaction == null || transaction.getAmount() == null) {
            return "—";
        }
        String type = transaction.getTransactionType();
        if (isDebit(type)) {
            return "PHP " + Formatters.signedMoney(transaction.getAmount().negate());
        }
        if (isCredit(type)) {
            return "PHP " + Formatters.signedMoney(transaction.getAmount());
        }
        return "PHP " + Formatters.money(transaction.getAmount());
    }

    public static String descriptionText(AdminTransaction transaction) {
        return transaction == null ? "—" : Formatters.nullable(transaction.getDescription());
    }

    private static String normalize(String type) {
        return type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
    }
}
