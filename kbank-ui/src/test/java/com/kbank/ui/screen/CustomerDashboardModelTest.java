package com.kbank.ui.screen;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.util.TransactionDisplay;

/**
 * Verifies dashboard data handling and state transitions without JavaFX or a
 * live backend.
 */
class CustomerDashboardModelTest {

    @Test
    void startsInLoadingStateWithNoData() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        assertEquals(CustomerDashboardModel.State.LOADING, model.state());
        assertTrue(model.accounts().isEmpty());
        assertTrue(model.recentTransactions().isEmpty());
        assertTrue(model.totalBalance().isEmpty());
        assertEquals(0, model.activeAccounts());
        assertNull(model.errorMessage());
    }

    @Test
    void loadedAccountsProduceReadyStateAndRealTotals() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(
                account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00"),
                account(2L, "KB1000000002", "CHECKING", "ACTIVE", "50.50"),
                account(3L, "KB1000000003", "SAVINGS", "FROZEN", "25.00")), List.of());

        assertEquals(CustomerDashboardModel.State.READY, model.state());
        assertEquals(3, model.accounts().size());
        assertEquals(new BigDecimal("175.50"), model.totalBalance().orElseThrow());
        assertEquals(2, model.activeAccounts());
        assertNull(model.errorMessage());
    }

    @Test
    void noAccountsProducesEmptyStateWithoutInventingAZeroBalance() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(), List.of());

        assertEquals(CustomerDashboardModel.State.EMPTY, model.state());
        assertTrue(model.totalBalance().isEmpty());
        assertEquals(0, model.activeAccounts());
    }

    @Test
    void missingAccountBalanceLeavesTotalUnknown() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(
                account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00"),
                account(2L, "KB1000000002", "CHECKING", "ACTIVE", null)), List.of());

        assertEquals(CustomerDashboardModel.State.READY, model.state());
        assertTrue(model.totalBalance().isEmpty(),
                "A total must not treat a missing balance as zero");
    }

    @Test
    void recentTransactionsAreMergedNewestFirstAndLimited() {
        CustomerDashboardModel model = new CustomerDashboardModel();
        List<AdminTransaction> transactions = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            transactions.add(transaction((long) i, 1L,
                    OffsetDateTime.parse("2026-09-23T12:00:00+08:00").plusMinutes(i)));
        }
        Collections.reverse(transactions);

        model.loaded(List.of(account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00")),
                transactions);

        assertEquals(CustomerDashboardModel.MAX_RECENT_TRANSACTIONS,
                model.recentTransactions().size());
        assertEquals(10L, model.recentTransactions().get(0).getId());
        assertEquals(9L, model.recentTransactions().get(1).getId());
        assertEquals(3L, model.recentTransactions().get(7).getId());
    }

    @Test
    void transactionsWithoutDatesSortLast() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00")),
                List.of(
                        transaction(1L, 1L, null),
                        transaction(2L, 1L, OffsetDateTime.parse("2026-09-23T12:00:00+08:00"))));

        assertEquals(2L, model.recentTransactions().get(0).getId());
        assertEquals(1L, model.recentTransactions().get(1).getId());
        assertNull(model.recentTransactions().get(1).getCreatedAt());
    }

    @Test
    void failureClearsDataAndRetryCanRecover() {
        CustomerDashboardModel model = new CustomerDashboardModel();
        model.loaded(List.of(account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00")),
                List.of(transaction(1L, 1L, OffsetDateTime.now())));

        model.failed("Unable to reach the MERIDIAN server. Please try again later.");

        assertEquals(CustomerDashboardModel.State.ERROR, model.state());
        assertEquals("Unable to reach the MERIDIAN server. Please try again later.",
                model.errorMessage());
        assertTrue(model.accounts().isEmpty());
        assertTrue(model.recentTransactions().isEmpty());
        assertTrue(model.totalBalance().isEmpty());

        model.loading();
        assertEquals(CustomerDashboardModel.State.LOADING, model.state());
        assertNull(model.errorMessage());

        model.loaded(List.of(account(2L, "KB1000000002", "CHECKING", "ACTIVE", "12.00")),
                List.of());
        assertEquals(CustomerDashboardModel.State.READY, model.state());
        assertEquals(new BigDecimal("12.00"), model.totalBalance().orElseThrow());
        assertNull(model.errorMessage());
    }

    @Test
    void nullInputsAreHandledSafely() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(null, null);

        assertEquals(CustomerDashboardModel.State.EMPTY, model.state());
        assertTrue(model.accounts().isEmpty());
        assertTrue(model.recentTransactions().isEmpty());
        assertFalse(model.totalBalance().isPresent());
    }

    @Test
    void blankFailureMessageFallsBackToSafeText() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.failed("   ");

        assertEquals("Something went wrong. Please try again.", model.errorMessage());
    }

    @Test
    void realProfileNameSkipsMissingMiddleName() {
        CustomerProfile profile = profile("Jane", null, "Doe");

        assertEquals("Jane Doe", CustomerDashboardModel.displayNameOf(profile));
    }

    @Test
    void realProfileNameIncludesAllPresentParts() {
        CustomerProfile profile = profile("Jane", "M", "Doe");

        assertEquals("Jane M Doe", CustomerDashboardModel.displayNameOf(profile));
    }

    @Test
    void incompleteProfileNameUsesAvailableParts() {
        assertEquals("Jane", CustomerDashboardModel.displayNameOf(profile("Jane", null, null)));
        assertEquals("Doe", CustomerDashboardModel.displayNameOf(profile(null, null, "Doe")));
        assertEquals("Jane Doe", CustomerDashboardModel.displayNameOf(profile("Jane", "  ", "Doe")));
    }

    @Test
    void missingProfileAndBlankNamesProduceNoFabricatedName() {
        assertNull(CustomerDashboardModel.displayNameOf(null));
        assertNull(CustomerDashboardModel.displayNameOf(profile(null, null, null)));
        assertNull(CustomerDashboardModel.displayNameOf(profile("  ", null, "  ")));
    }

    @Test
    void loadedProfileIsExposedForTheWelcomeSection() {
        CustomerDashboardModel model = new CustomerDashboardModel();
        CustomerProfile profile = profile("Jane", null, "Doe");

        model.loaded(profile,
                List.of(account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00")),
                List.of());

        assertEquals(profile, model.profile());
        assertEquals("Jane Doe", model.profileName());
    }

    @Test
    void closedAccountsAreExcludedFromAvailableBalance() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(
                account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00"),
                account(2L, "KB1000000002", "CHECKING", "FROZEN", "50.50"),
                account(3L, "KB1000000003", "SAVINGS", "CLOSED", "999.99")), List.of());

        assertEquals(new BigDecimal("150.50"), model.totalBalance().orElseThrow(),
                "CLOSED account balances must not count as available funds");
        assertEquals(2, model.availableAccountCount());
        assertEquals(3, model.accounts().size(), "CLOSED accounts remain visible");
        assertEquals(1, model.activeAccounts());
    }

    @Test
    void onlyClosedAccountsProduceNoAvailableTotal() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(
                account(1L, "KB1000000001", "SAVINGS", "CLOSED", "25.00")), List.of());

        assertEquals(CustomerDashboardModel.State.READY, model.state());
        assertTrue(model.totalBalance().isEmpty());
        assertEquals(0, model.availableAccountCount());
    }

    @Test
    void missingBalanceOnIncludedAccountLeavesTotalUnavailable() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(
                account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00"),
                account(2L, "KB1000000002", "SAVINGS", "FROZEN", null),
                account(3L, "KB1000000003", "SAVINGS", "CLOSED", "500.00")), List.of());

        assertTrue(model.totalBalance().isEmpty(),
                "Missing balances must not be treated as zero");
    }

    @Test
    void missingBalanceOnClosedAccountDoesNotAffectTotal() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(
                account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00"),
                account(2L, "KB1000000002", "SAVINGS", "CLOSED", null)), List.of());

        assertEquals(new BigDecimal("100.00"), model.totalBalance().orElseThrow());
        assertEquals(1, model.availableAccountCount());
    }

    @Test
    void bigDecimalAggregationKeepsScaleAndPrecision() {
        CustomerDashboardModel model = new CustomerDashboardModel();

        model.loaded(List.of(
                account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "0.10"),
                account(2L, "KB1000000002", "CHECKING", "ACTIVE", "0.20")), List.of());

        assertEquals(0, new BigDecimal("0.30").compareTo(model.totalBalance().orElseThrow()));
    }

    @Test
    void incomingAndOutgoingTransactionsKeepTheirBackendTypes() {
        CustomerDashboardModel model = new CustomerDashboardModel();
        AdminTransaction deposit = transaction(1L, 1L,
                OffsetDateTime.parse("2026-09-23T12:00:00+08:00"));
        deposit.setTransactionType("DEPOSIT");
        deposit.setAmount(new BigDecimal("250.00"));
        AdminTransaction withdrawal = transaction(2L, 1L,
                OffsetDateTime.parse("2026-09-23T12:01:00+08:00"));
        withdrawal.setTransactionType("TRANSFER_OUT");
        withdrawal.setAmount(new BigDecimal("75.00"));

        model.loaded(List.of(account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00")),
                List.of(deposit, withdrawal));

        AdminTransaction newest = model.recentTransactions().get(0);
        assertEquals("TRANSFER_OUT", newest.getTransactionType());
        assertEquals("Transfer Out", TransactionDisplay.typeLabel(newest.getTransactionType()));
        assertTrue(TransactionDisplay.isDebit(newest.getTransactionType()));
        assertFalse(TransactionDisplay.isCredit(newest.getTransactionType()));
        assertTrue(TransactionDisplay.isCredit(
                model.recentTransactions().get(1).getTransactionType()));
    }

    @Test
    void missingOptionalTransactionFieldsAreNeverFabricated() {
        AdminTransaction transaction = new AdminTransaction();
        transaction.setId(1L);
        transaction.setAccountId(1L);

        assertEquals("—", TransactionDisplay.typeLabel(transaction.getTransactionType()));
        assertEquals("—", TransactionDisplay.descriptionText(transaction));
        assertEquals("—", TransactionDisplay.amountText(transaction));
    }

    @Test
    void expiredSessionFailureClearsDataForRelogin() {
        CustomerDashboardModel model = new CustomerDashboardModel();
        model.loaded(List.of(account(1L, "KB1000000001", "SAVINGS", "ACTIVE", "100.00")),
                List.of());

        model.failed("Your session expired. Please sign in again.");

        assertEquals(CustomerDashboardModel.State.ERROR, model.state());
        assertTrue(model.accounts().isEmpty());
        assertTrue(model.totalBalance().isEmpty());
    }

    private CustomerProfile profile(String firstName, String middleName, String lastName) {
        CustomerProfile profile = new CustomerProfile();
        profile.setId(10L);
        profile.setFirstName(firstName);
        profile.setMiddleName(middleName);
        profile.setLastName(lastName);
        return profile;
    }

    private CustomerAccount account(Long id, String number, String type,
                                    String status, String balance) {
        CustomerAccount account = new CustomerAccount();
        account.setId(id);
        account.setAccountNumber(number);
        account.setAccountType(type);
        account.setStatus(status);
        account.setBalance(balance == null ? null : new BigDecimal(balance));
        return account;
    }

    private AdminTransaction transaction(Long id, Long accountId, OffsetDateTime createdAt) {
        AdminTransaction transaction = new AdminTransaction();
        transaction.setId(id);
        transaction.setAccountId(accountId);
        transaction.setTransactionType("DEPOSIT");
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setCreatedAt(createdAt);
        return transaction;
    }
}
