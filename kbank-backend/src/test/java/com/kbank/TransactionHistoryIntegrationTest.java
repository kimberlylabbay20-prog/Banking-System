package com.kbank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TransactionHistoryIntegrationTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Container
    static final PostgreSQLContainer<?> POSTGRES = TestDatabase.postgres();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Test
    void listReturnsHistoryNewestFirstForOwnedAccount() {
        String owner = registerAndLogin(unique("hist_order_owner"));
        long accountId = createAccountId(owner);
        deposit(owner, accountId, "100.00", null);
        withdraw(owner, accountId, "20.00", null);
        String other = registerAndLogin(unique("hist_order_other"));
        long otherAccountId = createAccountId(other);
        deposit(other, otherAccountId, "300.00", null);
        transfer(owner, accountNumber(accountId), accountNumber(otherAccountId), "30.00", null);

        ResponseEntity<Map> response = get("/api/accounts/" + accountId + "/transactions?page=0&size=20", owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(((Number) body.get("totalElements")).longValue()).isEqualTo(3);
        assertThat(((Number) body.get("totalPages")).intValue()).isEqualTo(1);
        assertThat(((Number) body.get("page")).intValue()).isEqualTo(0);
        assertThat(((Number) body.get("size")).intValue()).isEqualTo(20);
        List<Map<String, Object>> transactions = (List<Map<String, Object>>) body.get("transactions");
        assertThat(transactions).hasSize(3);
        assertThat(transactions.get(0).get("transactionType")).isEqualTo("TRANSFER_OUT");
        assertThat(transactions.get(1).get("transactionType")).isEqualTo("WITHDRAWAL");
        assertThat(transactions.get(2).get("transactionType")).isEqualTo("DEPOSIT");
    }

    @Test
    void listPaginatesRecordsCorrectly() {
        String owner = registerAndLogin(unique("hist_pag_owner"));
        long accountId = createAccountId(owner);
        for (int i = 0; i < 5; i++) {
            deposit(owner, accountId, "10.00", null);
        }

        ResponseEntity<Map> pageOne = get("/api/accounts/" + accountId + "/transactions?page=0&size=2", owner);
        ResponseEntity<Map> pageThree = get("/api/accounts/" + accountId + "/transactions?page=2&size=2", owner);

        assertThat(pageOne.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> bodyOne = pageOne.getBody();
        assertThat(((Number) bodyOne.get("totalElements")).longValue()).isEqualTo(5);
        assertThat(((Number) bodyOne.get("totalPages")).intValue()).isEqualTo(3);
        assertThat(((List<?>) bodyOne.get("transactions")).size()).isEqualTo(2);

        Map<String, Object> bodyThree = pageThree.getBody();
        assertThat(((List<?>) bodyThree.get("transactions")).size()).isEqualTo(1);

        List<Map<String, Object>> all = (List<Map<String, Object>>) bodyOne.get("transactions");
        assertThat(all.get(0).get("id")).isNotEqualTo(all.get(1).get("id"));
        assertThat(all.get(0).get("transactionType")).isEqualTo("DEPOSIT");
    }

    @Test
    void listCapsPageSizeAtMaximum() {
        String owner = registerAndLogin(unique("hist_cap_owner"));
        long accountId = createAccountId(owner);
        for (int i = 0; i < 5; i++) {
            deposit(owner, accountId, "10.00", null);
        }

        ResponseEntity<Map> response = get("/api/accounts/" + accountId + "/transactions?page=0&size=500", owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(((Number) body.get("size")).intValue()).isEqualTo(100);
        assertThat(((Number) body.get("totalElements")).longValue()).isEqualTo(5);
        assertThat(((List<?>) body.get("transactions")).size()).isEqualTo(5);
    }

    @Test
    void listRejectsOtherCustomersAccountAsNotFound() {
        String owner = registerAndLogin(unique("hist_owner"));
        String intruder = registerAndLogin(unique("hist_intruder"));
        long accountId = createAccountId(owner);
        deposit(owner, accountId, "10.00", null);

        ResponseEntity<Map> response = get("/api/accounts/" + accountId + "/transactions?page=0&size=20", intruder);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void listRejectsNonExistentAccountAsNotFound() {
        String owner = registerAndLogin(unique("hist_miss"));
        ResponseEntity<Map> response = get("/api/accounts/999999/transactions?page=0&size=20", owner);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void listRequiresAuthentication() {
        ResponseEntity<Map> response = get("/api/accounts/1/transactions?page=0&size=20", null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void getByIdReturnsTransactionForOwnedAccount() {
        String owner = registerAndLogin(unique("hist_byid_owner"));
        long accountId = createAccountId(owner);
        Map<String, Object> depositBody = deposit(owner, accountId, "45.50", "salary").getBody();
        long transactionId = ((Number) depositBody.get("id")).longValue();

        ResponseEntity<Map> response = get("/api/transactions/" + transactionId, owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(((Number) body.get("id")).longValue()).isEqualTo(transactionId);
        assertThat(body.get("transactionType")).isEqualTo("DEPOSIT");
        assertThat(((Number) body.get("accountId")).longValue()).isEqualTo(accountId);
        assertThat(((Number) body.get("amount")).doubleValue()).isEqualTo(45.50);
        assertThat(((Number) body.get("balanceBefore")).doubleValue()).isEqualTo(0.00);
        assertThat(((Number) body.get("balanceAfter")).doubleValue()).isEqualTo(45.50);
        assertThat(body.get("referenceNumber").toString()).startsWith("DEPOSIT-");
        assertThat(body.get("description")).isEqualTo("salary");
        assertThat(body.get("createdAt")).isNotNull();
    }

    @Test
    void getByIdReturns404ForUnknownTransaction() {
        String owner = registerAndLogin(unique("hist_byid_miss"));
        ResponseEntity<Map> response = get("/api/transactions/999999", owner);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getByIdReturns404ForOtherCustomersTransaction() {
        String owner = registerAndLogin(unique("hist_byid_owner2"));
        String intruder = registerAndLogin(unique("hist_byid_intruder"));
        long accountId = createAccountId(owner);
        long transactionId = ((Number) deposit(owner, accountId, "10.00", null).getBody().get("id")).longValue();

        ResponseEntity<Map> response = get("/api/transactions/" + transactionId, intruder);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().get("message").toString()).containsIgnoringCase("not found");
    }

    @Test
    void transferHistoryAppearsOnBothSourceAndDestinationAccounts() {
        String sourceOwner = registerAndLogin(unique("hist_tr_owner"));
        String destinationOwner = registerAndLogin(unique("hist_tr_dest"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);
        deposit(sourceOwner, sourceId, "100.00", null);

        transfer(sourceOwner, accountNumber(sourceId), accountNumber(destinationId), "40.00", "rent");

        List<Map<String, Object>> sourceHistory = accountHistory(sourceOwner, sourceId);
        List<Map<String, Object>> destinationHistory = accountHistory(destinationOwner, destinationId);

        assertThat(sourceHistory).hasSize(2);
        assertThat(sourceHistory.get(0).get("transactionType")).isEqualTo("TRANSFER_OUT");
        assertThat(((Number) sourceHistory.get(0).get("relatedAccountId")).longValue()).isEqualTo(destinationId);
        assertThat(((Number) sourceHistory.get(0).get("balanceBefore")).doubleValue()).isEqualTo(100.00);
        assertThat(((Number) sourceHistory.get(0).get("balanceAfter")).doubleValue()).isEqualTo(60.00);

        assertThat(destinationHistory).hasSize(1);
        assertThat(destinationHistory.get(0).get("transactionType")).isEqualTo("TRANSFER_IN");
        assertThat(((Number) destinationHistory.get(0).get("relatedAccountId")).longValue()).isEqualTo(sourceId);
        assertThat(((Number) destinationHistory.get(0).get("balanceBefore")).doubleValue()).isEqualTo(0.00);
        assertThat(((Number) destinationHistory.get(0).get("balanceAfter")).doubleValue()).isEqualTo(40.00);
    }

    private List<Map<String, Object>> accountHistory(String token, long accountId) {
        ResponseEntity<Map> response = get("/api/accounts/" + accountId + "/transactions?page=0&size=100", token);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (List<Map<String, Object>>) response.getBody().get("transactions");
    }

    private String accountNumber(long accountId) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT account_number FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId));
        return row.get("account_number").toString();
    }

    private ResponseEntity<Map> transfer(String token, String sourceNumber, String destinationNumber,
                                         String amount, String description) {
        Map<String, Object> body = new HashMap<>();
        body.put("sourceAccountNumber", sourceNumber);
        body.put("destinationAccountNumber", destinationNumber);
        body.put("amount", new BigDecimal(amount));
        body.put("description", description);
        return rest.exchange("/api/transfers", HttpMethod.POST,
                new HttpEntity<>(body, bearerHeaders(token)), Map.class);
    }

    private ResponseEntity<Map> deposit(String token, long accountId, String amount, String description) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount", new BigDecimal(amount));
        body.put("description", description);
        return rest.exchange("/api/accounts/" + accountId + "/deposit", HttpMethod.POST,
                new HttpEntity<>(body, bearerHeaders(token)), Map.class);
    }

    private ResponseEntity<Map> withdraw(String token, long accountId, String amount, String description) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount", new BigDecimal(amount));
        body.put("description", description);
        return rest.exchange("/api/accounts/" + accountId + "/withdraw", HttpMethod.POST,
                new HttpEntity<>(body, bearerHeaders(token)), Map.class);
    }

    private ResponseEntity<Map> get(String path, String token) {
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(null, bearerHeaders(token)), Map.class);
    }

    private long createAccountId(String token) {
        Map<String, Object> body = rest.exchange("/api/accounts", HttpMethod.POST,
                new HttpEntity<>(Map.of("accountType", "SAVINGS"), bearerHeaders(token)), Map.class).getBody();
        return ((Number) body.get("id")).longValue();
    }

    private String unique(String base) {
        return base + "_" + SEQUENCE.incrementAndGet();
    }

    private String registerAndLogin(String username) {
        Map<String, Object> body = new HashMap<>();
        body.put("username", username);
        body.put("email", username + "@example.com");
        body.put("password", "Password1!");
        body.put("firstName", "Test");
        body.put("middleName", "M");
        body.put("lastName", "User");
        body.put("phone", "1234567890");
        body.put("address", "Test Address");
        assertThat(post("/api/auth/register", body, null).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        Map<String, Object> login = post("/api/auth/login",
                Map.of("username", username, "password", "Password1!"), null).getBody();
        return login.get("token").toString();
    }

    private ResponseEntity<Map> post(String path, Object body, String token) {
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, bearerHeaders(token)), Map.class);
    }

    private HttpHeaders bearerHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return headers;
    }
}