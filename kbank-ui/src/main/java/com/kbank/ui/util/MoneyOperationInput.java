package com.kbank.ui.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Client-side validation for a deposit or withdrawal amount. The backend
 * remains authoritative; this only prevents obviously invalid input from being
 * submitted and keeps every monetary value in {@link BigDecimal}.
 * <p>
 * The limits mirror the backend request DTOs: a positive amount with at most
 * two decimal places and no more than 99999999999999999.99.
 */
public final class MoneyOperationInput {

    public static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
    public static final int MAX_DESCRIPTION_LENGTH = 255;

    private static final Pattern PLAIN_DECIMAL =
            Pattern.compile("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)");

    private final BigDecimal amount;
    private final String description;

    private MoneyOperationInput(BigDecimal amount, String description) {
        this.amount = amount;
        this.description = description;
    }

    /**
     * Parses and validates a money amount plus optional description.
     *
     * @throws IllegalArgumentException with a safe, user-presentable message
     */
    public static MoneyOperationInput parse(String amountText, String descriptionText) {
        String text = amountText == null ? "" : amountText.trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Enter an amount.");
        }
        if (!PLAIN_DECIMAL.matcher(text).matches()) {
            throw new IllegalArgumentException("Enter a valid amount, for example 100.00.");
        }

        BigDecimal parsed;
        try {
            parsed = new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a valid amount, for example 100.00.");
        }

        if (parsed.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (parsed.scale() > 2) {
            throw new IllegalArgumentException("Use at most two decimal places.");
        }
        if (parsed.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Amount is too large.");
        }

        String description = descriptionText == null ? null : descriptionText.trim();
        if (description != null && description.isEmpty()) {
            description = null;
        }
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "Description must be " + MAX_DESCRIPTION_LENGTH + " characters or fewer.");
        }

        return new MoneyOperationInput(parsed.setScale(2, RoundingMode.UNNECESSARY), description);
    }

    public BigDecimal amount() {
        return amount;
    }

    /**
     * Trimmed description, or {@code null} when the field was left blank.
     */
    public String description() {
        return description;
    }
}
