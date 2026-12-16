package com.kbank.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.kbank.ui.model.AccountBalance;
import com.kbank.ui.model.AdminAccount;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.CustomerAccount;
import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.CustomerProfileUpdate;
import com.kbank.ui.model.TransactionPage;
import com.kbank.ui.model.TransferResult;
import com.kbank.ui.model.UserSession;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the customer methods through the real HTTP transport against a
 * local stub server. No real backend, customer accounts, or money movements
 * are involved.
 */
class ApiClientCustomerHttpTest {

    private static final String ACCOUNT_JSON = """
            {"id":5,"accountNumber":"KB1000000001","accountType":"SAVINGS",
             "balance":1250.50,"status":"ACTIVE",
             "createdAt":"2026-09-23T19:30:00+08:00",
             "updatedAt":"2026-09-23T19:31:00+08:00"}
            """;

    private static final String PROFILE_JSON = """
            {"id":10,"userId":2,"firstName":"Jane","middleName":null,
             "lastName":"Doe","phone":"555-0100","address":"1 Main St",
             "createdAt":"2026-09-23T19:30:00+08:00",
             "updatedAt":"2026-09-23T19:30:00+08:00"}
            """;

    private static final String TRANSACTION_JSON = """
            {"id":1,"referenceNumber":"DEPOSIT-abc","accountId":5,
             "relatedAccountId":null,"transactionType":"DEPOSIT",
             "amount":250.00,"balanceBefore":0.00,"balanceAfter":250.00,
             "description":"paycheck","createdAt":"2026-09-23T19:33:40+08:00"}
            """;

    private static final String TRANSACTION_PAGE_JSON = """
            {"transactions":[{"id":1,"referenceNumber":"DEPOSIT-abc","accountId":5,
              "relatedAccountId":null,"transactionType":"DEPOSIT",
              "amount":250.00,"balanceBefore":0.00,"balanceAfter":250.00,
              "description":"paycheck","createdAt":"2026-09-23T19:33:40+08:00"}],
             "totalElements":1,"totalPages":1,"page":0,"size":20}
            """;

    private static final String TRANSFER_JSON = """
            {"sourceReferenceNumber":"TRANSFER_OUT-abc",
             "destinationReferenceNumber":"TRANSFER_IN-def",
             "sourceAccountId":5,"sourceAccountNumber":"KB1000000001",
             "destinationAccountId":8,"destinationAccountNumber":"KB1000000002",
             "amount":250.00,
             "sourceBalanceBefore":1000.00,"sourceBalanceAfter":750.00,
             "destinationBalanceBefore":100.00,"destinationBalanceAfter":350.00,
             "description":"rent"}
            """;

    private HttpServer server;
    private ApiClient client;
    private final AtomicReference<RecordedRequest> lastRequest = new AtomicReference<>();
    private volatile StubResponse stub;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        client = new ApiClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void getMyAccountsSendsBearerTokenAndParsesList() {
        stub(200, "[" + ACCOUNT_JSON + "]");

        List<CustomerAccount> accounts = client.getMyAccounts("jwt-token");

        assertEquals(1, accounts.size());
        assertEquals("KB1000000001", accounts.get(0).getAccountNumber());
        assertEquals(new BigDecimal("1250.50"), accounts.get(0).getBalance());

        RecordedRequest request = lastRequest();
        assertEquals("GET", request.method());
        assertEquals("/api/accounts", request.path());
        assertEquals("Bearer jwt-token", request.authorization());
        assertTrue(request.body().isEmpty());
    }

    @Test
    void createAccountAccepts201AndSendsAccountType() throws Exception {
        stub(201, ACCOUNT_JSON);

        CustomerAccount account = client.createAccount("jwt-token", "SAVINGS");

        assertEquals(5L, account.getId());
        assertEquals("SAVINGS", account.getAccountType());

        RecordedRequest request = lastRequest();
        assertEquals("POST", request.method());
        assertEquals("/api/accounts", request.path());
        assertTrue(request.contentType().startsWith("application/json"));

        JsonNode body = Json.mapper().readTree(request.body());
        assertEquals("SAVINGS", body.get("accountType").asText());
    }

    @Test
    void createAccountAlsoAccepts200() {
        stub(200, ACCOUNT_JSON);

        CustomerAccount account = client.createAccount("jwt-token", "CHECKING");

        assertEquals("KB1000000001", account.getAccountNumber());
    }

    @Test
    void getMyAccountAndBalanceUseOwnAccountPaths() {
        stub(200, ACCOUNT_JSON);
        CustomerAccount account = client.getMyAccount("jwt-token", 5L);
        assertEquals(5L, account.getId());
        assertEquals("/api/accounts/5", lastRequest().path());

        stub(200, """
                {"accountId":5,"accountNumber":"KB1000000001","balance":1250.50}
                """);
        AccountBalance balance = client.getMyAccountBalance("jwt-token", 5L);
        assertEquals(new BigDecimal("1250.50"), balance.getBalance());
        assertEquals("/api/accounts/5/balance", lastRequest().path());
    }

    @Test
    void depositSendsNumericAmountAndDescription() throws Exception {
        stub(200, TRANSACTION_JSON);

        AdminTransaction transaction =
                client.deposit("jwt-token", 5L, new BigDecimal("250.00"), "paycheck");

        assertEquals("DEPOSIT", transaction.getTransactionType());
        assertEquals(new BigDecimal("250.00"), transaction.getAmount());

        RecordedRequest request = lastRequest();
        assertEquals("POST", request.method());
        assertEquals("/api/accounts/5/deposit", request.path());

        JsonNode body = Json.mapper().readTree(request.body());
        assertTrue(body.get("amount").isNumber());
        assertEquals(0, body.get("amount").decimalValue().compareTo(new BigDecimal("250.00")));
        assertEquals("paycheck", body.get("description").asText());
    }

    @Test
    void withdrawOmitsBlankDescription() throws Exception {
        stub(200, TRANSACTION_JSON);

        client.withdraw("jwt-token", 5L, new BigDecimal("50.00"), "  ");

        RecordedRequest request = lastRequest();
        assertEquals("/api/accounts/5/withdraw", request.path());

        JsonNode body = Json.mapper().readTree(request.body());
        assertFalse(body.has("description"));
        assertEquals(0, body.get("amount").decimalValue().compareTo(new BigDecimal("50.00")));
    }

    @Test
    void depositRejectionPreservesSafeBackendMessage() {
        stub(409, "{\"message\":\"Insufficient balance\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.deposit("jwt-token", 5L, new BigDecimal("500.00"), "cash"));

        assertEquals(409, error.statusCode());
        assertEquals("Insufficient balance", error.getMessage());
        assertEquals("/api/accounts/5/deposit", lastRequest().path());
    }

    @Test
    void withdrawRejectionPreservesSafeBackendMessage() {
        stub(409, "{\"message\":\"Account is not active\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.withdraw("jwt-token", 5L, new BigDecimal("10.00"), null));

        assertEquals(409, error.statusCode());
        assertEquals("Account is not active", error.getMessage());
        assertEquals("/api/accounts/5/withdraw", lastRequest().path());
    }

    @Test
    void createAccountRejectionIsSurfacedSafely() {
        stub(409, "{\"message\":\"Resource already exists\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.createAccount("jwt-token", "SAVINGS"));

        assertEquals(409, error.statusCode());
        assertEquals("Resource already exists", error.getMessage());
        assertEquals("POST", lastRequest().method());
        assertEquals("/api/accounts", lastRequest().path());
    }

    @Test
    void accountTransactionsClampPagingAndParsePage() {
        stub(200, TRANSACTION_PAGE_JSON);

        TransactionPage page = client.getAccountTransactions("jwt-token", 5L, -3, 500);

        assertEquals(1, page.getTotalElements());
        assertEquals(1, page.getTransactions().size());
        assertEquals("DEPOSIT", page.getTransactions().get(0).getTransactionType());

        RecordedRequest request = lastRequest();
        assertEquals("/api/accounts/5/transactions", request.path());
        assertEquals("page=0&size=100", request.query());
    }

    @Test
    void getTransactionUsesTransactionPath() {
        stub(200, TRANSACTION_JSON);

        AdminTransaction transaction = client.getTransaction("jwt-token", 1L);

        assertEquals("DEPOSIT-abc", transaction.getReferenceNumber());
        assertEquals("/api/transactions/1", lastRequest().path());
    }

    @Test
    void accountTransactionsUsesRequestedPageAndSize() {
        stub(200, TRANSACTION_PAGE_JSON);

        client.getAccountTransactions("jwt-token", 5L, 2, 20);

        RecordedRequest request = lastRequest();
        assertEquals("GET", request.method());
        assertEquals("/api/accounts/5/transactions", request.path());
        assertEquals("page=2&size=20", request.query());
        assertEquals("Bearer jwt-token", request.authorization());
    }

    @Test
    void accountTransactionsFailureIsSurfacedSafely() {
        stub(404, "{\"message\":\"Account not found\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.getAccountTransactions("jwt-token", 999L, 0, 20));

        assertEquals(404, error.statusCode());
        assertEquals("Account not found", error.getMessage());
        assertEquals("/api/accounts/999/transactions", lastRequest().path());
    }

    @Test
    void getTransactionFailureIsSurfacedSafely() {
        stub(404, "{\"message\":\"Transaction not found\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.getTransaction("jwt-token", 999L));

        assertEquals(404, error.statusCode());
        assertEquals("Transaction not found", error.getMessage());
        assertEquals("/api/transactions/999", lastRequest().path());
    }

    @Test
    void transferPostsExpectedFieldsAndParsesResult() throws Exception {
        stub(200, TRANSFER_JSON);

        TransferResult result = client.transfer("jwt-token",
                "KB1000000001", "KB1000000002", new BigDecimal("250.00"), "rent");

        assertEquals("TRANSFER_OUT-abc", result.getSourceReferenceNumber());
        assertEquals(new BigDecimal("750.00"), result.getSourceBalanceAfter());
        assertEquals("rent", result.getDescription());

        RecordedRequest request = lastRequest();
        assertEquals("POST", request.method());
        assertEquals("/api/transfers", request.path());

        JsonNode body = Json.mapper().readTree(request.body());
        assertEquals("KB1000000001", body.get("sourceAccountNumber").asText());
        assertEquals("KB1000000002", body.get("destinationAccountNumber").asText());
        assertEquals(0, body.get("amount").decimalValue().compareTo(new BigDecimal("250.00")));
        assertEquals("rent", body.get("description").asText());
    }

    @Test
    void transferMissingDestinationPreservesBackendMessage() {
        stub(404, "{\"message\":\"Destination account not found\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.transfer("jwt-token", "KB100000000001",
                        "KB999999999999", new BigDecimal("25.00"), null));

        assertEquals(404, error.statusCode());
        assertEquals("Destination account not found", error.getMessage());
        assertEquals("/api/transfers", lastRequest().path());
    }

    @Test
    void transferInactiveSourcePreservesBackendMessage() {
        stub(409, "{\"message\":\"Source account is not active\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.transfer("jwt-token", "KB100000000001",
                        "KB100000000002", new BigDecimal("25.00"), null));

        assertEquals(409, error.statusCode());
        assertEquals("Source account is not active", error.getMessage());
        assertEquals("POST", lastRequest().method());
    }

    @Test
    void profileGetAndUpdateUseCustomerMePath() throws Exception {
        stub(200, PROFILE_JSON);
        CustomerProfile profile = client.getMyProfile("jwt-token");
        assertEquals("Jane Doe", profile.displayName());
        assertEquals("/api/customers/me", lastRequest().path());

        CustomerProfileUpdate update = new CustomerProfileUpdate();
        update.setFirstName("Jane");
        update.setMiddleName("M");
        update.setLastName("Doe");
        update.setPhone("555-0100");
        update.setAddress("2 Main St");

        stub(200, PROFILE_JSON);
        client.updateMyProfile("jwt-token", update);

        RecordedRequest request = lastRequest();
        assertEquals("PUT", request.method());
        assertEquals("/api/customers/me", request.path());

        JsonNode body = Json.mapper().readTree(request.body());
        assertEquals("Jane", body.get("firstName").asText());
        assertEquals("M", body.get("middleName").asText());
        assertEquals("Doe", body.get("lastName").asText());
        assertEquals("555-0100", body.get("phone").asText());
        assertEquals("2 Main St", body.get("address").asText());

        // Only the five UpdateCustomerRequest fields may ever be sent.
        assertFalse(body.has("id"));
        assertFalse(body.has("userId"));
        assertFalse(body.has("username"));
        assertFalse(body.has("email"));
        assertFalse(body.has("role"));
        assertFalse(body.has("status"));
    }

    @Test
    void meUsesApiMePathAndParsesIdentity() {
        stub(200, """
                {"id":2,"username":"customer1","email":"jane@example.com",
                 "role":"CUSTOMER","status":"ACTIVE"}
                """);

        UserSession identity = client.me("jwt-token");

        assertEquals("customer1", identity.getUsername());
        assertEquals("jane@example.com", identity.getEmail());
        assertEquals("CUSTOMER", identity.getRole());
        assertEquals("ACTIVE", identity.getStatus());

        RecordedRequest request = lastRequest();
        assertEquals("GET", request.method());
        assertEquals("/api/me", request.path());
        assertEquals("Bearer jwt-token", request.authorization());
    }

    @Test
    void profileUpdateFailureIsSurfacedSafely() {
        stub(400, "{\"message\":\"Validation failed\"}");

        CustomerProfileUpdate update = new CustomerProfileUpdate();
        update.setFirstName(" ");
        update.setLastName("Doe");

        ApiException error = assertThrows(ApiException.class,
                () -> client.updateMyProfile("jwt-token", update));

        assertEquals(400, error.statusCode());
        assertEquals("Validation failed", error.getMessage());
        assertEquals("PUT", lastRequest().method());
        assertEquals("/api/customers/me", lastRequest().path());
    }

    @Test
    void backendErrorMessageIsPreserved() {
        stub(409, "{\"message\":\"Insufficient balance\"}");

        ApiException error = assertThrows(ApiException.class,
                () -> client.transfer("jwt-token", "KB1000000001", "KB1000000002",
                        new BigDecimal("250.00"), "rent"));

        assertEquals(409, error.statusCode());
        assertEquals("Insufficient balance", error.getMessage());
    }

    @Test
    void forbiddenWithoutBodyUsesNeutralFallback() {
        stub(403, "");

        ApiException error = assertThrows(ApiException.class,
                () -> client.getMyAccounts("jwt-token"));

        assertEquals(403, error.statusCode());
        assertEquals("Access denied. You do not have permission to perform this action.",
                error.getMessage());
    }

    @Test
    void emptySuccessfulBodyFailsSafely() {
        stub(200, "");

        ApiException error = assertThrows(ApiException.class,
                () -> client.getMyProfile("jwt-token"));

        assertEquals(200, error.statusCode());
        assertEquals("The server returned an empty response.", error.getMessage());
    }

    @Test
    void adminMethodsStillSendBearerAndParse() {
        stub(200, """
                [{"id":5,"customerId":10,"accountNumber":"KB1000000001",
                  "accountType":"SAVINGS","balance":1250.50,"status":"FROZEN",
                  "customerFirstName":"Jane","customerLastName":"Doe"}]
                """);

        List<AdminAccount> accounts = client.adminAccounts("admin-token");

        assertEquals(1, accounts.size());
        assertTrue(accounts.get(0).isFrozen());
        assertEquals("Jane Doe", accounts.get(0).ownerName());

        RecordedRequest request = lastRequest();
        assertEquals("/api/admin/accounts", request.path());
        assertEquals("Bearer admin-token", request.authorization());
    }

    private void stub(int status, String body) {
        this.stub = new StubResponse(status, body);
    }

    private RecordedRequest lastRequest() {
        RecordedRequest request = lastRequest.get();
        assertNotNull(request, "No HTTP request was recorded");
        return request;
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        lastRequest.set(new RecordedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getRawQuery(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                body));

        StubResponse current = stub;
        if (current == null) {
            current = new StubResponse(200, "{}");
        }
        byte[] payload = current.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(current.status(), payload.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(payload);
        }
    }

    private record StubResponse(int status, String body) {
    }

    private record RecordedRequest(String method,
                                   String path,
                                   String query,
                                   String authorization,
                                   String contentType,
                                   String body) {
    }
}
