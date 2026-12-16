package com.kbank.ui.screen;

import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.TransactionPage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the transaction history state machine and pagination boundaries
 * without instantiating JavaFX controls.
 */
class CustomerTransactionsModelTest {

    @Test
    void startsLoadingWithNoNavigation() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        assertEquals(CustomerTransactionsModel.State.LOADING, model.state());
        assertTrue(model.transactions().isEmpty());
        assertEquals(1, model.displayPage());
        assertEquals(1, model.displayTotalPages());
        assertFalse(model.hasPrevious());
        assertFalse(model.hasNext());
        assertNull(model.errorMessage());
    }

    @Test
    void middlePageEnablesBothDirections() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.loaded(page(1, 5, 95, transaction(1L), transaction(2L)));

        assertEquals(CustomerTransactionsModel.State.READY, model.state());
        assertEquals(2, model.transactions().size());
        assertEquals(2, model.displayPage());
        assertEquals(5, model.displayTotalPages());
        assertEquals(95, model.totalElements());
        assertTrue(model.hasPrevious());
        assertTrue(model.hasNext());
    }

    @Test
    void firstPageHasNoPrevious() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.loaded(page(0, 3, 60, transaction(1L)));

        assertFalse(model.hasPrevious());
        assertTrue(model.hasNext());
        assertEquals(1, model.displayPage());
    }

    @Test
    void lastPageHasNoNext() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.loaded(page(4, 5, 95, transaction(1L)));

        assertTrue(model.hasPrevious());
        assertFalse(model.hasNext());
        assertEquals(5, model.displayPage());
    }

    @Test
    void singlePageHasNoNavigation() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.loaded(page(0, 1, 1, transaction(1L)));

        assertFalse(model.hasPrevious());
        assertFalse(model.hasNext());
        assertEquals(1, model.displayTotalPages());
    }

    @Test
    void emptyPageIsEmptyAndHasNoNavigation() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.loaded(page(0, 0, 0));

        assertEquals(CustomerTransactionsModel.State.EMPTY, model.state());
        assertTrue(model.transactions().isEmpty());
        assertFalse(model.hasPrevious());
        assertFalse(model.hasNext());
        assertEquals(1, model.displayTotalPages());
    }

    @Test
    void emptyPageKeepsBackendTotalWhenPresent() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.loaded(page(2, 3, 44));

        assertEquals(CustomerTransactionsModel.State.EMPTY, model.state());
        assertEquals(44, model.totalElements());
        assertEquals(3, model.displayPage());
        assertEquals(3, model.displayTotalPages());
        assertTrue(model.hasPrevious());
        assertFalse(model.hasNext());
    }

    @Test
    void failureClearsTransactionsAndExplainsWhy() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();
        model.loaded(page(0, 1, 1, transaction(1L)));

        model.failed("Unable to reach the MERIDIAN server. Please try again later.");

        assertEquals(CustomerTransactionsModel.State.ERROR, model.state());
        assertTrue(model.transactions().isEmpty());
        assertFalse(model.hasPrevious());
        assertFalse(model.hasNext());
        assertEquals("Unable to reach the MERIDIAN server. Please try again later.",
                model.errorMessage());
    }

    @Test
    void blankFailureMessageUsesSafeFallback() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.failed("   ");

        assertEquals("Something went wrong. Please try again.", model.errorMessage());
    }

    @Test
    void loadingAfterDataReturnsToLoadingState() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();
        model.loaded(page(1, 2, 30, transaction(1L)));

        model.loading();

        assertEquals(CustomerTransactionsModel.State.LOADING, model.state());
        assertTrue(model.transactions().isEmpty());
        assertFalse(model.hasPrevious());
        assertFalse(model.hasNext());
        assertNull(model.errorMessage());
    }

    @Test
    void nullPageIsHandledAsEmpty() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();

        model.loaded(null);

        assertEquals(CustomerTransactionsModel.State.EMPTY, model.state());
        assertTrue(model.transactions().isEmpty());
        assertEquals(0, model.totalElements());
        assertEquals(1, model.displayTotalPages());
    }

    @Test
    void nullTransactionsAreIgnored() {
        CustomerTransactionsModel model = new CustomerTransactionsModel();
        TransactionPage data = page(0, 1, 2, transaction(1L));
        List<AdminTransaction> withNull = new ArrayList<>(Arrays.asList(transaction(1L), null));
        data.setTransactions(withNull);

        model.loaded(data);

        assertEquals(CustomerTransactionsModel.State.READY, model.state());
        assertEquals(1, model.transactions().size());
    }

    private static TransactionPage page(int page, int totalPages, long totalElements,
                                        AdminTransaction... transactions) {
        TransactionPage data = new TransactionPage();
        data.setTransactions(List.of(transactions));
        data.setPage(page);
        data.setSize(20);
        data.setTotalPages(totalPages);
        data.setTotalElements(totalElements);
        return data;
    }

    private static AdminTransaction transaction(Long id) {
        AdminTransaction transaction = new AdminTransaction();
        transaction.setId(id);
        transaction.setAccountId(5L);
        transaction.setTransactionType("DEPOSIT");
        return transaction;
    }
}
