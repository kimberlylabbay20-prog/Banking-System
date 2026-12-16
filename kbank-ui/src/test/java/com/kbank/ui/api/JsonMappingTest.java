package com.kbank.ui.api;

import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.model.AdminCustomer;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.LoginResult;
import com.kbank.ui.model.TransactionPage;
import com.kbank.ui.model.UserSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the client-side DTO mapping against the exact JSON shapes the
 * backend returns.
 */
class JsonMappingTest {

    @Test
    void parsesLoginResult() {
        LoginResult result = Json.read(
                "{\"token\":\"a.jwt.token\",\"tokenType\":\"Bearer\",\"expiresInMs\":86400000}",
                LoginResult.class);
        assertEquals("a.jwt.token", result.getToken());
        assertEquals("Bearer", result.getTokenType());
        assertEquals(86400000L, result.getExpiresInMs());
    }

    @Test
    void parsesUserSessionAdmin() {
        UserSession session = Json.read(
                "{\"id\":1,\"username\":\"admin\",\"email\":\"admin@localhost\",\"role\":\"ADMIN\",\"status\":\"ACTIVE\"}",
                UserSession.class);
        assertEquals("admin", session.getUsername());
        assertTrue(session.isAdmin());
    }

    @Test
    void rejectsCustomerRole() {
        UserSession session = Json.read(
                "{\"id\":2,\"username\":\"jane\",\"role\":\"CUSTOMER\",\"status\":\"ACTIVE\"}",
                UserSession.class);
        assertTrue(session.isAdmin() == false, "CUSTOMER must not pass the admin gate");
    }

    @Test
    void parsesAdminCustomerList() {
        String json = "[{\"id\":10,\"userId\":2,\"username\":\"jane\",\"email\":\"jane@localhost\","
                + "\"firstName\":\"Jane\",\"middleName\":null,\"lastName\":\"Doe\",\"phone\":\"555-0100\","
                + "\"address\":\"1 Main St\",\"status\":\"ACTIVE\","
                + "\"createdAt\":\"2026-09-23T19:30:00+08:00\",\"updatedAt\":\"2026-09-23T19:30:00+08:00\"}]";
        List<AdminCustomer> customers = Json.read(json, new com.fasterxml.jackson.core.type.TypeReference<>() { });
        assertEquals(1, customers.size());
        AdminCustomer customer = customers.get(0);
        assertEquals(10L, customer.getId());
        assertEquals("jane", customer.getUsername());
        assertEquals("ACTIVE", customer.getStatus());
        assertEquals("Jane Doe", customer.displayName());
        assertNotNull(customer.getCreatedAt());
    }

    @Test
    void parsesAdminAccount() {
        String json = "[{\"id\":5,\"customerId\":10,\"accountNumber\":\"KB1000000001\","
                + "\"accountType\":\"SAVINGS\",\"balance\":1250.50,\"status\":\"FROZEN\","
                + "\"customerFirstName\":\"Jane\",\"customerLastName\":\"Doe\"}]";
        List<AdminAccount> accounts = Json.read(json, new com.fasterxml.jackson.core.type.TypeReference<>() { });
        AdminAccount account = accounts.get(0);
        assertEquals("KB1000000001", account.getAccountNumber());
        assertEquals("SAVINGS", account.getAccountType());
        assertEquals(new BigDecimal("1250.50"), account.getBalance());
        assertTrue(account.isFrozen());
        assertEquals("Jane Doe", account.ownerName());
    }

    @Test
    void parsesTransactionPage() {
        String json = "{\"transactions\":[{"
                + "\"id\":1,\"referenceNumber\":\"DEPOSIT-abc123\",\"accountId\":5,\"relatedAccountId\":null,"
                + "\"transactionType\":\"DEPOSIT\",\"amount\":250.00,\"balanceBefore\":0.00,"
                + "\"balanceAfter\":250.00,\"description\":\"smoke deposit\","
                + "\"createdAt\":\"2026-09-23T19:33:40+08:00\"}],"
                + "\"totalElements\":1,\"totalPages\":1,\"page\":0,\"size\":20}";
        TransactionPage page = Json.read(json, TransactionPage.class);
        assertEquals(1, page.getTotalElements());
        assertEquals(1, page.getTotalPages());
        AdminTransaction transaction = page.getTransactions().get(0);
        assertEquals("DEPOSIT", transaction.getTransactionType());
        assertTrue(transaction.isCredit());
        assertEquals(new BigDecimal("250.00"), transaction.getAmount());
        assertNotNull(transaction.getCreatedAt());
    }

    @Test
    void parsesMessageFromErrorBody() {
        assertEquals("Invalid username or password",
                Json.messageOf("{\"message\":\"Invalid username or password\"}"));
        assertEquals("Access denied", Json.messageOf("{\"message\":\"Access denied\"}"));
        assertEquals(null, Json.messageOf("not-json-at-all"));
        assertEquals(null, Json.messageOf(""));
        assertEquals(null, Json.messageOf("{\"code\":42}"));
    }
}