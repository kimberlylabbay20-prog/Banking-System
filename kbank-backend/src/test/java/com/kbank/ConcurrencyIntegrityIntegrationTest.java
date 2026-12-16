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
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrencyIntegrityIntegrationTest {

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
    void overlappingCrossTransfersDoNotDeadlockAndKeepBalancesConsistent() throws Exception {
        String ownerA = registerAndLogin(unique("conc_a"));
        String ownerB = registerAndLogin(unique("conc_b"));
        long accountA = createAccountId(ownerA);
        long accountB = createAccountId(ownerB);
        String numberA = accountNumber(accountA);
        String numberB = accountNumber(accountB);
        deposit(ownerA, accountA, "100.00", null);
        deposit(ownerB, accountB, "100.00", null);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<ResponseEntity<Map>> results;
        try {
            CountDownLatch start = new CountDownLatch(1);
            Callable<ResponseEntity<Map>> aToB = () -> {
                await(start);
                return transfer(ownerA, numberA, numberB, "30.00", null);
            };
            Callable<ResponseEntity<Map>> bToA = () -> {
                await(start);
                return transfer(ownerB, numberB, numberA, "20.00", null);
            };
            Future<ResponseEntity<Map>> first = pool.submit(aToB);
            Future<ResponseEntity<Map>> second = pool.submit(bToA);
            start.countDown();
            results = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertThat(results).allSatisfy(response -> assertThat(response.getStatusCode())
                .withFailMessage("Expected OK but was %s body=%s", response.getStatusCode(), response.getBody())
                .isEqualTo(HttpStatus.OK));

        assertBalance(accountA, 90.00);
        assertBalance(accountB, 110.00);
        assertThat(countHistory(accountA, "TRANSFER_OUT")).isEqualTo(1);
        assertThat(countHistory(accountA, "TRANSFER_IN")).isEqualTo(1);
        assertThat(countHistory(accountB, "TRANSFER_OUT")).isEqualTo(1);
        assertThat(countHistory(accountB, "TRANSFER_IN")).isEqualTo(1);
    }

    @Test
    void concurrentWithdrawalsCannotMakeBalanceNegative() throws Exception {
        String owner = registerAndLogin(unique("conc_overdraw"));
        long accountId = createAccountId(owner);
        deposit(owner, accountId, "100.00", null);

        ExecutorService pool = Executors.newFixedThreadPool(3);
        List<ResponseEntity<Map>> results;
        try {
            CountDownLatch start = new CountDownLatch(1);
            Callable<ResponseEntity<Map>> attempt = () -> {
                await(start);
                return withdraw(owner, accountId, "100.00", null);
            };
            List<Future<ResponseEntity<Map>>> futures = List.of(pool.submit(attempt),
                    pool.submit(attempt), pool.submit(attempt));
            start.countDown();
            results = new java.util.ArrayList<>();
            for (Future<ResponseEntity<Map>> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }

        long okCount = results.stream().filter(r -> r.getStatusCode() == HttpStatus.OK).count();
        long conflictCount = results.stream().filter(r -> r.getStatusCode() == HttpStatus.CONFLICT).count();
        assertThat(okCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(2);

        assertBalance(accountId, 0.00);
        assertThat(countHistory(accountId, "WITHDRAWAL")).isEqualTo(1);
    }

    private void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    private void assertBalance(long accountId, double expected) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT balance FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId));
        assertThat(((Number) row.get("balance")).doubleValue()).isEqualTo(expected);
    }

    private int countHistory(long accountId, String type) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions WHERE account_id = :accountId AND transaction_type = :type",
                new MapSqlParameterSource("accountId", accountId).addValue("type", type), Long.class);
        return count.intValue();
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
        if (description != null) {
            body.put("description", description);
        }
        return post("/api/transfers", body, token);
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