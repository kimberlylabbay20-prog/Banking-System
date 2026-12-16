package com.kbank.ui.screen;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.kbank.ui.model.CustomerAccount;

/**
 * Verifies the customer UI mirrors the backend's ACTIVE-only money movement
 * rule and explains frozen/closed accounts honestly.
 */
class CustomerAccountOperationsTest {

    @Test
    void activeAccountAllowsMoneyMovement() {
        CustomerAccount account = account("ACTIVE");

        assertTrue(CustomerAccountOperations.canMoveMoney(account));
    }

    @Test
    void frozenAccountBlocksMoneyMovement() {
        CustomerAccount account = account("FROZEN");

        assertFalse(CustomerAccountOperations.canMoveMoney(account));
        assertTrue(CustomerAccountOperations.unavailableReason(account).contains("frozen"));
    }

    @Test
    void closedAccountBlocksMoneyMovement() {
        CustomerAccount account = account("CLOSED");

        assertFalse(CustomerAccountOperations.canMoveMoney(account));
        assertTrue(CustomerAccountOperations.unavailableReason(account).contains("closed"));
    } //just to recognize that the backend has a "CLOSED" status, even though it is not used in the UI

    @Test
    void nullAndUnknownStatusesBlockMoneyMovementSafely() {
        assertFalse(CustomerAccountOperations.canMoveMoney(null));
        assertTrue(CustomerAccountOperations.unavailableReason(null).contains("not active"));

        CustomerAccount unknown = account("INACTIVE");
        assertFalse(CustomerAccountOperations.canMoveMoney(unknown));
        assertEquals("This account is not active. Deposits and withdrawals are unavailable.",
                CustomerAccountOperations.unavailableReason(unknown));
    }

    @Test
    void statusMatchingIsCaseInsensitive() {
        assertTrue(CustomerAccountOperations.canMoveMoney(account("active")));
        assertFalse(CustomerAccountOperations.canMoveMoney(account(" frozen ")));
    }

    @Test
    void eligibleSourcesIncludeOnlyActiveCompleteAccounts() {
        CustomerAccount active = account(1L, "KB100000000001", "ACTIVE");
        CustomerAccount frozen = account(2L, "KB100000000002", "FROZEN");
        CustomerAccount closed = account(3L, "KB100000000003", "CLOSED");
        CustomerAccount noNumber = account(4L, null, "ACTIVE");
        CustomerAccount incomplete = new CustomerAccount();
        incomplete.setAccountNumber("KB100000000005");
        incomplete.setStatus("ACTIVE");

        List<CustomerAccount> eligible = CustomerAccountOperations.eligibleSources(
                Arrays.asList(null, frozen, active, closed, noNumber, incomplete));

        assertEquals(List.of(active), eligible);
    }

    @Test
    void eligibleSourcesPreserveBackendOrder() {
        CustomerAccount first = account(1L, "KB100000000001", "ACTIVE");
        CustomerAccount second = account(2L, "KB100000000002", "ACTIVE");

        assertEquals(List.of(first, second),
                CustomerAccountOperations.eligibleSources(List.of(first, second)));
    }

    @Test
    void eligibleSourcesHandleNullListsSafely() {
        assertTrue(CustomerAccountOperations.eligibleSources(null).isEmpty());
    }

    private CustomerAccount account(String status) {
        return account(1L, "KB1000000001", status);
    }

    private CustomerAccount account(Long id, String number, String status) {
        CustomerAccount account = new CustomerAccount();
        account.setId(id);
        account.setAccountNumber(number);
        account.setAccountType("SAVINGS");
        account.setStatus(status);
        return account;
    }
}
