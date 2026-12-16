package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerAccount;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies customer account list state transitions without JavaFX or a live
 * backend.
 */
class CustomerAccountsModelTest {

    @Test
    void startsLoadingWithNoAccounts() {
        CustomerAccountsModel model = new CustomerAccountsModel();

        assertEquals(CustomerAccountsModel.State.LOADING, model.state());
        assertTrue(model.accounts().isEmpty());
        assertNull(model.errorMessage());
        assertEquals(0, model.activeCount());
    }

    @Test
    void loadedAccountsProduceReadyStateAndStatusCounts() {
        CustomerAccountsModel model = new CustomerAccountsModel();

        model.loaded(List.of(
                account(1L, "ACTIVE"),
                account(2L, "ACTIVE"),
                account(3L, "FROZEN"),
                account(4L, "CLOSED")));

        assertEquals(CustomerAccountsModel.State.READY, model.state());
        assertEquals(4, model.accounts().size());
        assertEquals(2, model.activeCount());
        assertEquals(1, model.frozenCount());
        assertEquals(1, model.closedCount());
        assertNull(model.errorMessage());
    }

    @Test
    void noAccountsProducesEmptyState() {
        CustomerAccountsModel model = new CustomerAccountsModel();

        model.loaded(List.of());

        assertEquals(CustomerAccountsModel.State.EMPTY, model.state());
        assertTrue(model.accounts().isEmpty());
        assertEquals(0, model.activeCount());
    }

    @Test
    void failureClearsDataAndRetryCanRecover() {
        CustomerAccountsModel model = new CustomerAccountsModel();
        model.loaded(List.of(account(1L, "ACTIVE")));

        model.failed("Unable to reach the MERIDIAN server. Please try again later.");

        assertEquals(CustomerAccountsModel.State.ERROR, model.state());
        assertEquals("Unable to reach the MERIDIAN server. Please try again later.",
                model.errorMessage());
        assertTrue(model.accounts().isEmpty());
        assertEquals(0, model.activeCount());

        model.loading();
        assertEquals(CustomerAccountsModel.State.LOADING, model.state());
        assertNull(model.errorMessage());

        model.loaded(List.of(account(2L, "FROZEN")));
        assertEquals(CustomerAccountsModel.State.READY, model.state());
        assertEquals(1, model.frozenCount());
        assertNull(model.errorMessage());
    }

    @Test
    void nullListsAndNullEntriesAreHandledSafely() {
        CustomerAccountsModel model = new CustomerAccountsModel();

        model.loaded(null);
        assertEquals(CustomerAccountsModel.State.EMPTY, model.state());

        model.loaded(java.util.Arrays.asList(null, account(1L, "ACTIVE"), null));
        assertEquals(CustomerAccountsModel.State.READY, model.state());
        assertEquals(1, model.accounts().size());
    }

    @Test
    void blankFailureMessageFallsBackToSafeText() {
        CustomerAccountsModel model = new CustomerAccountsModel();

        model.failed("   ");

        assertEquals("Something went wrong. Please try again.", model.errorMessage());
    }

    private CustomerAccount account(Long id, String status) {
        CustomerAccount account = new CustomerAccount();
        account.setId(id);
        account.setAccountNumber("KB100000000" + id);
        account.setAccountType("SAVINGS");
        account.setBalance(new BigDecimal("10.00"));
        account.setStatus(status);
        return account;
    }
}
