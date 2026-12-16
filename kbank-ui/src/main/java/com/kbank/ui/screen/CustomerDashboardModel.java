package com.kbank.ui.screen;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerProfile;

/**
 * Presentation state for the customer dashboard. Kept free of JavaFX so the
 * loading/empty/ready/error transitions and the real-data calculations can be
 * unit tested without starting a toolkit or contacting the backend.
 * <p>
 * The dashboard never fabricates financial data. CLOSED accounts are excluded
 * from the available-balance total because their funds are no longer available
 * to the customer. A missing balance on an included account makes the total
 * unavailable rather than treating the balance as zero.
 */
public final class CustomerDashboardModel {

    public static final int MAX_RECENT_TRANSACTIONS = 8;

    private static final Comparator<AdminTransaction> RECENT_ORDER =
            Comparator.comparing(AdminTransaction::getCreatedAt,
                            Comparator.nullsLast(Comparator.<OffsetDateTime>reverseOrder()))
                    .thenComparing(AdminTransaction::getId,
                            Comparator.nullsLast(Comparator.<Long>reverseOrder()));

    public enum State {
        LOADING,
        EMPTY,
        READY,
        ERROR
    }

    private State state = State.LOADING;
    private CustomerProfile profile;
    private String profileName;
    private List<CustomerAccount> accounts = List.of();
    private List<AdminTransaction> recentTransactions = List.of();
    private BigDecimal totalBalance;
    private int activeAccounts;
    private int availableAccountCount;
    private String errorMessage;

    public State state() {
        return state;
    }

    /**
     * Real customer profile from GET /api/customers/me, or null when the
     * profile request failed. Never a placeholder identity.
     */
    public CustomerProfile profile() {
        return profile;
    }

    /**
     * Real display name derived from the customer profile. Missing name parts
     * are skipped; an entirely missing name becomes the safe fallback text.
     */
    public String profileName() {
        return profileName;
    }

    public List<CustomerAccount> accounts() {
        return accounts;
    }

    public List<AdminTransaction> recentTransactions() {
        return recentTransactions;
    }

    /**
     * Sum of all non-CLOSED account balances, or empty when there are no
     * included accounts or any included balance is missing. A missing balance
     * is never treated as zero.
     */
    public Optional<BigDecimal> totalBalance() {
        return Optional.ofNullable(totalBalance);
    }

    public int activeAccounts() {
        return activeAccounts;
    }

    /**
     * Number of accounts whose balance is included in the available total.
     */
    public int availableAccountCount() {
        return availableAccountCount;
    }

    public String errorMessage() {
        return errorMessage;
    }

    public void loading() {
        state = State.LOADING;
        accounts = List.of();
        recentTransactions = List.of();
        totalBalance = null;
        activeAccounts = 0;
        availableAccountCount = 0;
        errorMessage = null;
    }

    public void loaded(List<CustomerAccount> loadedAccounts,
                       List<AdminTransaction> loadedTransactions) {
        loaded(null, loadedAccounts, loadedTransactions);
    }

    public void loaded(CustomerProfile loadedProfile,
                       List<CustomerAccount> loadedAccounts,
                       List<AdminTransaction> loadedTransactions) {
        profile = loadedProfile;
        profileName = displayNameOf(loadedProfile);
        accounts = safeAccounts(loadedAccounts);
        recentTransactions = recent(loadedTransactions);
        totalBalance = totalBalanceOf(accounts);
        activeAccounts = (int) accounts.stream().filter(CustomerAccount::isActive).count();
        availableAccountCount = (int) accounts.stream()
                .filter(CustomerDashboardModel::countsTowardAvailableBalance)
                .count();
        errorMessage = null;
        state = accounts.isEmpty() ? State.EMPTY : State.READY;
    }

    public void failed(String message) {
        state = State.ERROR;
        accounts = List.of();
        recentTransactions = List.of();
        totalBalance = null;
        activeAccounts = 0;
        availableAccountCount = 0;
        errorMessage = message == null || message.isBlank()
                ? "Something went wrong. Please try again."
                : message;
    }

    /**
     * Pure display-name rule: first, middle and last names are included only
     * when present, so null middle names never appear and partial profiles
     * still produce useful text.
     */
    public static String displayNameOf(CustomerProfile customer) {
        if (customer == null) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        addPart(parts, customer.getFirstName());
        addPart(parts, customer.getMiddleName());
        addPart(parts, customer.getLastName());
        return parts.isEmpty() ? null : String.join(" ", parts);
    }

    /**
     * Available balance excludes CLOSED accounts. FROZEN accounts remain
     * visible and included because their ledger balance is still the
     * customer's money; the UI labels their status separately.
     */
    static boolean countsTowardAvailableBalance(CustomerAccount account) {
        return account != null && !account.isClosed();
    }

    private static void addPart(List<String> parts, String value) {
        if (value != null && !value.isBlank()) {
            parts.add(value.trim());
        }
    }

    private static List<CustomerAccount> safeAccounts(List<CustomerAccount> source) {
        if (source == null) {
            return List.of();
        }
        List<CustomerAccount> safe = new ArrayList<>();
        for (CustomerAccount account : source) {
            if (account != null) {
                safe.add(account);
            }
        }
        return List.copyOf(safe);
    }

    private static List<AdminTransaction> recent(List<AdminTransaction> source) {
        if (source == null) {
            return List.of();
        }
        return source.stream()
                .filter(Objects::nonNull)
                .sorted(RECENT_ORDER)
                .limit(MAX_RECENT_TRANSACTIONS)
                .toList();
    }

    private static BigDecimal totalBalanceOf(List<CustomerAccount> accounts) {
        BigDecimal total = BigDecimal.ZERO;
        boolean included = false;
        for (CustomerAccount account : accounts) {
            if (!countsTowardAvailableBalance(account)) {
                continue;
            }
            included = true;
            if (account.getBalance() == null) {
                return null;
            }
            total = total.add(account.getBalance());
        }
        return included ? total : null;
    }
}
