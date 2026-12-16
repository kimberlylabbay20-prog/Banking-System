package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerAccount;

import java.util.List;
import java.util.Objects;

/**
 * Customer-facing money-movement rules. The backend remains authoritative; these
 * checks mirror its ACTIVE-only rule so the UI never offers a deposit or
 * withdrawal that would be rejected.
 */
public final class CustomerAccountOperations {

    private CustomerAccountOperations() {
    }

    public static boolean canMoveMoney(CustomerAccount account) {
        return account != null && account.isActive();
    }

    /**
     * Active accounts with a usable backend account number, in the order the
     * backend returned them. Frozen, closed and incomplete accounts are not
     * eligible transfer sources.
     */
    public static List<CustomerAccount> eligibleSources(List<CustomerAccount> accounts) {
        if (accounts == null) {
            return List.of();
        }
        return accounts.stream()
                .filter(Objects::nonNull)
                .filter(account -> account.getId() != null)
                .filter(account -> account.getAccountNumber() != null
                        && !account.getAccountNumber().isBlank())
                .filter(CustomerAccountOperations::canMoveMoney)
                .toList();
    }

    public static String unavailableReason(CustomerAccount account) {
        if (account != null && account.isFrozen()) {
            return "This account is frozen. Deposits and withdrawals are unavailable "
                    + "until MERIDIAN changes the account back to ACTIVE.";
        }
        if (account != null && account.isClosed()) {
            return "This account is closed. No deposits or withdrawals can be made.";
        }
        return "This account is not active. Deposits and withdrawals are unavailable.";
    }
}
