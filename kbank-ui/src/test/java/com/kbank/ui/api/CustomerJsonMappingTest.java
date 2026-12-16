package com.kbank.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.kbank.ui.model.AccountBalance;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.CustomerProfileUpdate;
import com.kbank.ui.model.TransactionPage;
import com.kbank.ui.model.TransferResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the customer-facing model mappings against the exact JSON shapes
 * produced by the backend customer endpoints.
 */
class CustomerJsonMappingTest {

    @Test
    void parsesCustomerProfileWithNullableFields() {
        String json = "{\"id\":10,\"userId\":2,\"firstName\":\"Jane\","
                + "\"middleName\":null,\"lastName\":\"Doe\",\"phone\":null,"
                + "\"address\":\"1 Main St\","
                + "\"createdAt\":\"2026-09-23T19:30:00+08:00\","
                + "\"updatedAt\":\"2026-09-23T19:30:00+08:00\"}";

        CustomerProfile profile = Json.read(json, CustomerProfile.class);

        assertEquals(10L, profile.getId());
        assertEquals(2L, profile.getUserId());
        assertEquals("Jane Doe", profile.displayName());
        assertEquals("1 Main St", profile.getAddress());
        assertNull(profile.getMiddleName());
        assertNull(profile.getPhone());
        assertNotNull(profile.getCreatedAt());
        assertEquals(OffsetDateTime.parse("2026-09-23T19:30:00+08:00"), profile.getCreatedAt());
    }

    @Test
    void parsesCustomerAccountAndPreservesDecimalScale() {
        String json = "{\"id\":5,\"accountNumber\":\"KB1000000001\","
                + "\"accountType\":\"SAVINGS\",\"balance\":1250.50,"
                + "\"status\":\"ACTIVE\","
                + "\"createdAt\":\"2026-09-23T19:30:00+08:00\","
                + "\"updatedAt\":\"2026-09-23T19:31:00+08:00\"}";

        CustomerAccount account = Json.read(json, CustomerAccount.class);

        assertEquals(5L, account.getId());
        assertEquals("KB1000000001", account.getAccountNumber());
        assertEquals("SAVINGS", account.getAccountType());
        assertEquals(new BigDecimal("1250.50"), account.getBalance());
        assertEquals(2, account.getBalance().scale());
        assertEquals("ACTIVE", account.getStatus());
        assertTrue(account.isActive());
        assertFalse(account.isFrozen());
        assertFalse(account.isClosed());
        assertNotNull(account.getCreatedAt());
    }

    @Test
    void missingBalanceStaysNullInsteadOfFakeZero() {
        CustomerAccount account = Json.read(
                "{\"id\":6,\"accountNumber\":\"KB1000000002\","
                        + "\"accountType\":\"CHECKING\",\"status\":\"FROZEN\"}",
                CustomerAccount.class);

        assertNull(account.getBalance());
        assertTrue(account.isFrozen());
    }

    @Test
    void parsesAccountBalance() {
        AccountBalance balance = Json.read(
                "{\"accountId\":5,\"accountNumber\":\"KB1000000001\",\"balance\":0.00}",
                AccountBalance.class);

        assertEquals(5L, balance.getAccountId());
        assertEquals("KB1000000001", balance.getAccountNumber());
        assertEquals(new BigDecimal("0.00"), balance.getBalance());
    }

    @Test
    void parsesTransferResult() {
        String json = "{\"sourceReferenceNumber\":\"TRANSFER_OUT-abc\","
                + "\"destinationReferenceNumber\":\"TRANSFER_IN-def\","
                + "\"sourceAccountId\":5,\"sourceAccountNumber\":\"KB1000000001\","
                + "\"destinationAccountId\":8,\"destinationAccountNumber\":\"KB1000000002\","
                + "\"amount\":250.00,"
                + "\"sourceBalanceBefore\":1000.00,\"sourceBalanceAfter\":750.00,"
                + "\"destinationBalanceBefore\":100.00,\"destinationBalanceAfter\":350.00,"
                + "\"description\":\"rent\"}";

        TransferResult result = Json.read(json, TransferResult.class);

        assertEquals("TRANSFER_OUT-abc", result.getSourceReferenceNumber());
        assertEquals("TRANSFER_IN-def", result.getDestinationReferenceNumber());
        assertEquals(5L, result.getSourceAccountId());
        assertEquals(8L, result.getDestinationAccountId());
        assertEquals(new BigDecimal("250.00"), result.getAmount());
        assertEquals(new BigDecimal("750.00"), result.getSourceBalanceAfter());
        assertEquals(new BigDecimal("350.00"), result.getDestinationBalanceAfter());
        assertEquals("rent", result.getDescription());
    }

    @Test
    void parsesCustomerTransactionPageWithNullRelatedAccount() {
        String json = "{\"transactions\":["
                + "{\"id\":1,\"referenceNumber\":\"DEPOSIT-abc\",\"accountId\":5,"
                + "\"relatedAccountId\":null,\"transactionType\":\"DEPOSIT\","
                + "\"amount\":250.00,\"balanceBefore\":0.00,\"balanceAfter\":250.00,"
                + "\"description\":null,\"createdAt\":\"2026-09-23T19:33:40+08:00\"},"
                + "{\"id\":2,\"referenceNumber\":\"TRANSFER_IN-def\",\"accountId\":5,"
                + "\"relatedAccountId\":8,\"transactionType\":\"TRANSFER_IN\","
                + "\"amount\":50.00,\"balanceBefore\":250.00,\"balanceAfter\":300.00,"
                + "\"description\":\"top up\",\"createdAt\":\"2026-09-23T19:35:00+08:00\"}],"
                + "\"totalElements\":2,\"totalPages\":1,\"page\":0,\"size\":20}";

        TransactionPage page = Json.read(json, TransactionPage.class);

        assertEquals(2, page.getTotalElements());
        assertEquals(1, page.getTotalPages());
        assertEquals(2, page.getTransactions().size());

        AdminTransaction deposit = page.getTransactions().get(0);
        assertNull(deposit.getRelatedAccountId());
        assertNull(deposit.getDescription());
        assertTrue(deposit.isCredit());

        AdminTransaction transferIn = page.getTransactions().get(1);
        assertEquals(8L, transferIn.getRelatedAccountId());
        assertEquals(new BigDecimal("50.00"), transferIn.getAmount());
        assertTrue(transferIn.isCredit());
    }

    @Test
    void serializesProfileUpdateUsingBackendFieldNames() throws Exception {
        CustomerProfileUpdate update = new CustomerProfileUpdate();
        update.setFirstName("Jane");
        update.setMiddleName("M");
        update.setLastName("Doe");
        update.setPhone("555-0100");
        update.setAddress("1 Main St");

        JsonNode node = Json.mapper().readTree(Json.write(update));

        assertEquals(5, node.size());
        assertEquals("Jane", node.get("firstName").asText());
        assertEquals("M", node.get("middleName").asText());
        assertEquals("Doe", node.get("lastName").asText());
        assertEquals("555-0100", node.get("phone").asText());
        assertEquals("1 Main St", node.get("address").asText());
    }

    @Test
    void emptyProfileObjectMapsSafely() {
        CustomerProfile profile = Json.read("{}", CustomerProfile.class);

        assertNull(profile.getId());
        assertNull(profile.getFirstName());
        assertEquals("", profile.displayName());
    }
}
