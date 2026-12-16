package com.kbank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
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
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TransactionIntegrityIntegrationTest {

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
    void withdrawalRecordingFailureRollsBackBalanceUpdate() {
        String token = registerAndLogin(unique("int_owner"));
        long accountId = createAccountId(token);
        deposit(token, accountId, "50.00", null);
        createRejectingWithdrawTrigger();

        try {
            ResponseEntity<Map> response = withdraw(token, accountId, "20.00", "TRIGGER_FAIL");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        } finally {
            dropRejectingWithdrawTrigger();
        }

        assertBalance(accountId, 50.00);
        assertThat(countHistory(accountId)).isEqualTo(1);
        assertThat(countHistory(accountId, "WITHDRAWAL")).isEqualTo(0);
    }

    @Test
    void transactionHistoryIsImmutableAtTheDatabaseLevel() {
        String token = registerAndLogin(unique("imm_owner"));
        long accountId = createAccountId(token);
        ResponseEntity<Map> depositResponse = deposit(token, accountId, "30.00", "original-note");
        long transactionId = ((Number) depositResponse.getBody().get("id")).longValue();

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE transactions SET description = 'hacked' WHERE id = :id",
                new MapSqlParameterSource("id", transactionId)))
                .isInstanceOf(DataAccessException.class);

        assertThatThrownBy(() -> jdbc.update(
                "DELETE FROM transactions WHERE id = :id",
                new MapSqlParameterSource("id", transactionId)))
                .isInstanceOf(DataAccessException.class);

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT description, amount FROM transactions WHERE id = :id",
                new MapSqlParameterSource("id", transactionId));
        assertThat(row.get("description")).isEqualTo("original-note");
        assertThat(((Number) row.get("amount")).doubleValue()).isEqualTo(30.00);
        assertThat(countHistory(accountId)).isEqualTo(1);
    }

    private void createRejectingWithdrawTrigger() {
        jdbc.getJdbcOperations().execute("""
                CREATE OR REPLACE FUNCTION reject_withdraw_test() RETURNS trigger AS $$
                BEGIN
                    IF NEW.description = 'TRIGGER_FAIL' THEN
                        RAISE EXCEPTION 'forced withdrawal insert failure';
                    END IF;
                    RETURN NEW;
                END;
                $$ LANGUAGE plpgsql;
                """);
        jdbc.getJdbcOperations().execute("""
                DROP TRIGGER IF EXISTS trg_reject_withdraw_test ON transactions;
                CREATE TRIGGER trg_reject_withdraw_test
                BEFORE INSERT ON transactions
                FOR EACH ROW EXECUTE FUNCTION reject_withdraw_test();
                """);
    }

    private void dropRejectingWithdrawTrigger() {
        jdbc.getJdbcOperations().execute("DROP TRIGGER IF EXISTS trg_reject_withdraw_test ON transactions");
    }

    private void assertBalance(long accountId, double expected) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT balance FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId));
        assertThat(((Number) row.get("balance")).doubleValue()).isEqualTo(expected);
    }

    private int countHistory(long accountId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions WHERE account_id = :accountId",
                new MapSqlParameterSource("accountId", accountId), Long.class);
        return count.intValue();
    }

    private int countHistory(long accountId, String type) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions WHERE account_id = :accountId AND transaction_type = :type",
                new MapSqlParameterSource("accountId", accountId).addValue("type", type), Long.class);
        return count.intValue();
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

    private long createAccountId(String token) {
        Map<String, Object> body = post("/api/accounts", Map.of("accountType", "SAVINGS"), token).getBody();
        return ((Number) body.get("id")).longValue();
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