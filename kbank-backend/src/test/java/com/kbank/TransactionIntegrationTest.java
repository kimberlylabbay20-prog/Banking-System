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
class TransactionIntegrationTest {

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
    void successfulDepositIncreasesBalanceAndRecordsHistory() {
        String token = registerAndLogin(unique("tx_owner_1"));
        long accountId = createAccountId(token);

        ResponseEntity<Map> response = deposit(token, accountId, "250.75", "first deposit");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body.get("transactionType")).isEqualTo("DEPOSIT");
        assertThat(((Number) body.get("amount")).doubleValue()).isEqualTo(250.75);
        assertThat(((Number) body.get("balanceBefore")).doubleValue()).isEqualTo(0.00);
        assertThat(((Number) body.get("balanceAfter")).doubleValue()).isEqualTo(250.75);
        assertThat(body.get("referenceNumber").toString()).startsWith("DEPOSIT-");

        assertStatus(accountId, "ACTIVE");
        assertBalance(accountId, 250.75);
        assertHistory(accountId, "DEPOSIT", "DEPOSIT-", 1);
    }

    @Test
    void successfulWithdrawalDecreasesBalanceAndRecordsHistory() {
        String token = registerAndLogin(unique("tx_owner_2"));
        long accountId = createAccountId(token);
        deposit(token, accountId, "100.00", null);

        ResponseEntity<Map> response = withdraw(token, accountId, "40.50", "cash out");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body.get("transactionType")).isEqualTo("WITHDRAWAL");
        assertThat(((Number) body.get("amount")).doubleValue()).isEqualTo(40.50);
        assertThat(((Number) body.get("balanceBefore")).doubleValue()).isEqualTo(100.00);
        assertThat(((Number) body.get("balanceAfter")).doubleValue()).isEqualTo(59.50);
        assertThat(body.get("referenceNumber").toString()).startsWith("WITHDRAWAL-");

        assertStatus(accountId, "ACTIVE");
        assertBalance(accountId, 59.50);
        assertHistory(accountId, "WITHDRAWAL", "WITHDRAWAL-", 1);
    }

    @Test
    void consecutiveDepositsTrackCorrectBalanceBeforeAndAfter() {
        String token = registerAndLogin(unique("tx_owner_3"));
        long accountId = createAccountId(token);

        deposit(token, accountId, "10.00", null);
        ResponseEntity<Map> second = deposit(token, accountId, "20.00", null);

        assertThat(((Number) second.getBody().get("balanceBefore")).doubleValue()).isEqualTo(10.00);
        assertThat(((Number) second.getBody().get("balanceAfter")).doubleValue()).isEqualTo(30.00);
    }

    @Test
    void zeroAndNegativeAmountsAreRejected() {
        String token = registerAndLogin(unique("tx_owner_4"));
        long accountId = createAccountId(token);

        ResponseEntity<Map> zeroDeposit = deposit(token, accountId, "0.00", null);
        ResponseEntity<Map> negativeWithdraw = withdraw(token, accountId, "-5.00", null);

        assertThat(zeroDeposit.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(negativeWithdraw.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertBalance(accountId, 0.00);
        assertThat(countHistory(accountId)).isEqualTo(0);
    }

    @Test
    void insufficientBalanceRejectsWithdrawalWithoutChanges() {
        String token = registerAndLogin(unique("tx_owner_5"));
        long accountId = createAccountId(token);
        deposit(token, accountId, "50.00", null);

        ResponseEntity<Map> response = withdraw(token, accountId, "50.01", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("message").toString()).containsIgnoringCase("insufficient");
        assertBalance(accountId, 50.00);
        assertHistory(accountId, "WITHDRAWAL", "WITHDRAWAL-", 0);
    }

    @Test
    void frozenAccountRejectsDepositAndWithdrawal() {
        String token = registerAndLogin(unique("tx_owner_6"));
        long accountId = createAccountId(token);
        setStatus(accountId, "FROZEN");

        ResponseEntity<Map> depositResponse = deposit(token, accountId, "10.00", null);
        ResponseEntity<Map> withdrawResponse = withdraw(token, accountId, "5.00", null);

        assertThat(depositResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(depositResponse.getBody().get("message").toString()).containsIgnoringCase("not active");
        assertThat(withdrawResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertStatus(accountId, "FROZEN");
        assertBalance(accountId, 0.00);
        assertThat(countHistory(accountId)).isEqualTo(0);
    }

    @Test
    void closedAccountRejectsDepositAndWithdrawal() {
        String token = registerAndLogin(unique("tx_owner_7"));
        long accountId = createAccountId(token);
        setStatus(accountId, "CLOSED");

        ResponseEntity<Map> depositResponse = deposit(token, accountId, "10.00", null);
        ResponseEntity<Map> withdrawResponse = withdraw(token, accountId, "5.00", null);

        assertThat(depositResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(withdrawResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertStatus(accountId, "CLOSED");
        assertBalance(accountId, 0.00);
        assertThat(countHistory(accountId)).isEqualTo(0);
    }

    @Test
    void unauthorizedCustomerCannotDepositOrWithdraw() {
        String ownerToken = registerAndLogin(unique("tx_owner_8"));
        long accountId = createAccountId(ownerToken);
        String otherToken = registerAndLogin(unique("tx_intruder"));

        ResponseEntity<Map> depositResponse = deposit(otherToken, accountId, "10.00", null);
        ResponseEntity<Map> withdrawResponse = withdraw(otherToken, accountId, "5.00", null);

        assertThat(depositResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(withdrawResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertBalance(accountId, 0.00);
        assertStatus(accountId, "ACTIVE");
    }

    @Test
    void rollbackWhenTransactionInsertionFails() {
        String token = registerAndLogin(unique("tx_owner_9"));
        long accountId = createAccountId(token);
        createRejectingTrigger();

        try {
            ResponseEntity<Map> response = deposit(token, accountId, "100.00", "TRIGGER_FAIL");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        } finally {
            dropRejectingTrigger();
        }

        assertBalance(accountId, 0.00);
        assertThat(countHistory(accountId)).isEqualTo(0);
        assertThat(jdbc.queryForObject("SELECT balance FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId), BigDecimal.class).doubleValue()).isEqualTo(0.00);
    }

    private void createRejectingTrigger() {
        jdbc.getJdbcOperations().execute("""
                CREATE OR REPLACE FUNCTION reject_test_insert() RETURNS trigger AS $$
                BEGIN
                    IF NEW.description = 'TRIGGER_FAIL' THEN
                        RAISE EXCEPTION 'forced insert failure';
                    END IF;
                    RETURN NEW;
                END;
                $$ LANGUAGE plpgsql;
                """);
        jdbc.getJdbcOperations().execute("""
                DROP TRIGGER IF EXISTS trg_reject_test ON transactions;
                CREATE TRIGGER trg_reject_test
                BEFORE INSERT ON transactions
                FOR EACH ROW EXECUTE FUNCTION reject_test_insert();
                """);
    }

    private void dropRejectingTrigger() {
        jdbc.getJdbcOperations().execute("DROP TRIGGER IF EXISTS trg_reject_test ON transactions");
    }

    private void assertStatus(long accountId, String expectedStatus) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT status FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId));
        assertThat(row.get("status")).isEqualTo(expectedStatus);
    }

    private void assertBalance(long accountId, double expected) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT balance FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId));
        assertThat(((Number) row.get("balance")).doubleValue()).isEqualTo(expected);
    }

    private void assertHistory(long accountId, String type, String referencePrefix, int expectedCount) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT transaction_type, amount, balance_before, balance_after, reference_number "
                        + "FROM transactions WHERE account_id = :accountId AND transaction_type = :type",
                new MapSqlParameterSource("accountId", accountId).addValue("type", type));
        assertThat(rows).hasSize(expectedCount);
        if (expectedCount > 0) {
            Map<String, Object> row = rows.get(0);
            assertThat(row.get("transaction_type")).isEqualTo(type);
            assertThat(row.get("reference_number").toString()).startsWith(referencePrefix);
        }
    }

    private int countHistory(long accountId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions WHERE account_id = :accountId",
                new MapSqlParameterSource("accountId", accountId), Long.class);
        return count.intValue();
    }

    private void setStatus(long accountId, String status) {
        jdbc.update("UPDATE accounts SET status = :status WHERE id = :id",
                new MapSqlParameterSource("id", accountId).addValue("status", status));
    }

    private ResponseEntity<Map> deposit(String token, long accountId, String amount, String description) {
        return post("/api/accounts/" + accountId + "/deposit", amountBody(amount, description), token);
    }

    private ResponseEntity<Map> withdraw(String token, long accountId, String amount, String description) {
        return post("/api/accounts/" + accountId + "/withdraw", amountBody(amount, description), token);
    }

    private Map<String, Object> amountBody(String amount, String description) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount", new BigDecimal(amount));
        if (description != null) {
            body.put("description", description);
        }
        return body;
    }

    private long createAccountId(String token) {
        Map<String, Object> body = post("/api/accounts", Map.of("accountType", "SAVINGS"), token).getBody();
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