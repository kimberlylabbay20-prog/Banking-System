package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.util.MoneyOperationInput;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Validated customer transfer form values. The backend still validates every
 * field and owns the actual money movement; this prevents obviously invalid
 * requests from being submitted and matches the backend account-number format.
 */
public record TransferInput(CustomerAccount source,
                            String destinationAccountNumber,
                            BigDecimal amount,
                            String description) {

    private static final Pattern ACCOUNT_NUMBER = Pattern.compile("^KB\\d{12}$");

    public static TransferInput validate(CustomerAccount source,
                                         String destinationText,
                                         String amountText,
                                         String descriptionText) {
        if (source == null) {
            throw new IllegalArgumentException("Select a source account.");
        }
        if (!CustomerAccountOperations.canMoveMoney(source)) {
            throw new IllegalArgumentException("The selected source account is not active.");
        }
        if (source.getAccountNumber() == null || source.getAccountNumber().isBlank()) {
            throw new IllegalArgumentException("Select a valid source account.");
        }

        String destination = destinationText == null
                ? ""
                : destinationText.trim().toUpperCase(Locale.ROOT);
        if (destination.isEmpty()) {
            throw new IllegalArgumentException("Enter a destination account number.");
        }
        if (!ACCOUNT_NUMBER.matcher(destination).matches()) {
            throw new IllegalArgumentException(
                    "Enter a valid MERIDIAN account number (KB followed by 12 digits).");
        }

        String sourceNumber = source.getAccountNumber() == null
                ? ""
                : source.getAccountNumber().trim().toUpperCase(Locale.ROOT);
        if (destination.equals(sourceNumber)) {
            throw new IllegalArgumentException(
                    "Source and destination accounts must be different.");
        }

        MoneyOperationInput money = MoneyOperationInput.parse(amountText, descriptionText);
        return new TransferInput(source, destination, money.amount(), money.description());
    }
}
