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
class TransferIntegrationTest {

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
    void successfulTransferMovesFundsAndRecordsBothHistoryRows() {
        String sourceOwner = registerAndLogin(unique("tr_owner_a"));
        String destinationOwner = registerAndLogin(unique("tr_owner_b"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);
        String sourceNumber = accountNumber(sourceId);
        String destinationNumber = accountNumber(destinationId);
        deposit(sourceOwner, sourceId, "200.00", null);

        ResponseEntity<Map> response = transfer(sourceOwner, sourceNumber, destinationNumber, "75.50", "lunch split");

        assertThat(response.getStatusCode())
                .withFailMessage("Unexpected status %s body=%s", response.getStatusCode(), response.getBody())
                .isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body.get("sourceReferenceNumber").toString()).startsWith("TRANSFER_OUT-");
        assertThat(body.get("destinationReferenceNumber").toString()).startsWith("TRANSFER_IN-");
        assertThat(body.get("sourceReferenceNumber")).isNotEqualTo(body.get("destinationReferenceNumber"));
        assertThat(((Number) body.get("sourceAccountId")).longValue()).isEqualTo(sourceId);
        assertThat(((Number) body.get("destinationAccountId")).longValue()).isEqualTo(destinationId);
        assertThat(((Number) body.get("amount")).doubleValue()).isEqualTo(75.50);
        assertThat(((Number) body.get("sourceBalanceBefore")).doubleValue()).isEqualTo(200.00);
        assertThat(((Number) body.get("sourceBalanceAfter")).doubleValue()).isEqualTo(124.50);
        assertThat(((Number) body.get("destinationBalanceBefore")).doubleValue()).isEqualTo(0.00);
        assertThat(((Number) body.get("destinationBalanceAfter")).doubleValue()).isEqualTo(75.50);
        assertThat(body.get("description")).isEqualTo("lunch split");

        assertBalance(sourceId, 124.50);
        assertBalance(destinationId, 75.50);
        assertStatus(sourceId, "ACTIVE");
        assertStatus(destinationId, "ACTIVE");

        Map<String, Object> transferOut = historyRow(sourceId, "TRANSFER_OUT");
        Map<String, Object> transferIn = historyRow(destinationId, "TRANSFER_IN");
        assertThat(transferOut.get("related_account_id")).isEqualTo(destinationId);
        assertThat(transferIn.get("related_account_id")).isEqualTo(sourceId);
        assertThat(transferOut.get("reference_number")).isEqualTo(body.get("sourceReferenceNumber"));
        assertThat(transferIn.get("reference_number")).isEqualTo(body.get("destinationReferenceNumber"));
        assertThat(((Number) transferOut.get("balance_before")).doubleValue()).isEqualTo(200.00);
        assertThat(((Number) transferOut.get("balance_after")).doubleValue()).isEqualTo(124.50);
        assertThat(((Number) transferIn.get("balance_before")).doubleValue()).isEqualTo(0.00);
        assertThat(((Number) transferIn.get("balance_after")).doubleValue()).isEqualTo(75.50);
        assertThat(transferOut.get("description")).isEqualTo("lunch split");
        assertThat(transferIn.get("description")).isEqualTo("lunch split");
        assertThat(countHistory(sourceId, "TRANSFER_OUT")).isEqualTo(1);
        assertThat(countHistory(destinationId, "TRANSFER_IN")).isEqualTo(1);
    }

    @Test
    void concurrentTransfersOnlyDebitAvailableFunds() throws Exception {
        String sourceOwner = registerAndLogin(unique("tr_conc_owner"));
        String destinationOwner = registerAndLogin(unique("tr_conc_dest"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);
        String sourceNumber = accountNumber(sourceId);
        String destinationNumber = accountNumber(destinationId);
        deposit(sourceOwner, sourceId, "100.00", null);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<ResponseEntity<Map>> results;
        try {
            CountDownLatch start = new CountDownLatch(1);
            Callable<ResponseEntity<Map>> attempt = () -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                return transfer(sourceOwner, sourceNumber, destinationNumber, "100.00", null);
            };
            Future<ResponseEntity<Map>> first = pool.submit(attempt);
            Future<ResponseEntity<Map>> second = pool.submit(attempt);
            start.countDown();
            results = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        long okCount = results.stream().filter(r -> r.getStatusCode() == HttpStatus.OK).count();
        long conflictCount = results.stream().filter(r -> r.getStatusCode() == HttpStatus.CONFLICT).count();
        assertThat(okCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(1);

        assertBalance(sourceId, 0.00);
        assertBalance(destinationId, 100.00);
        assertThat(countHistory(sourceId, "TRANSFER_OUT")).isEqualTo(1);
        assertThat(countHistory(destinationId, "TRANSFER_IN")).isEqualTo(1);
    }

    @Test
    void concurrentDepositsAreAtomic() throws Exception {
        String owner = registerAndLogin(unique("tr_atomic"));
        long accountId = createAccountId(owner);

        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        Callable<ResponseEntity<Map>> depositor = () -> {
            try {
                start.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
            return deposit(owner, accountId, "10.00", null);
        };
        List<Callable<ResponseEntity<Map>>> tasks = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            tasks.add(depositor);
        }
        List<Future<ResponseEntity<Map>>> futures = new java.util.ArrayList<>();
        for (Callable<ResponseEntity<Map>> task : tasks) {
            futures.add(pool.submit(task));
        }
        start.countDown();

        int okCount;
        try {
            okCount = 0;
            for (Future<ResponseEntity<Map>> future : futures) {
                if (future.get(30, TimeUnit.SECONDS).getStatusCode() == HttpStatus.OK) {
                    okCount++;
                }
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(okCount).isEqualTo(10);
        assertBalance(accountId, 100.00);
        assertThat(countHistory(accountId, "DEPOSIT")).isEqualTo(10);
    }

    @Test
    void insufficientBalanceRejectsTransferWithoutChanges() {
        String sourceOwner = registerAndLogin(unique("tr_insuf_owner"));
        String destinationOwner = registerAndLogin(unique("tr_insuf_dest"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);
        deposit(sourceOwner, sourceId, "50.00", null);

        ResponseEntity<Map> response = transfer(sourceOwner, accountNumber(sourceId),
                accountNumber(destinationId), "50.01", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("message").toString()).containsIgnoringCase("insufficient");
        assertBalance(sourceId, 50.00);
        assertBalance(destinationId, 0.00);
        assertThat(countHistory(sourceId, "TRANSFER_OUT")).isEqualTo(0);
        assertThat(countHistory(destinationId, "TRANSFER_IN")).isEqualTo(0);
    }

    @Test
    void zeroAmountIsRejected() {
        String sourceOwner = registerAndLogin(unique("tr_zero_owner"));
        String destinationOwner = registerAndLogin(unique("tr_zero_dest"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);

        ResponseEntity<Map> response = transfer(sourceOwner, accountNumber(sourceId),
                accountNumber(destinationId), "0.00", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertBalance(sourceId, 0.00);
        assertBalance(destinationId, 0.00);
    }

    @Test
    void sameAccountTransferIsRejected() {
        String owner = registerAndLogin(unique("tr_same"));
        long accountId = createAccountId(owner);
        deposit(owner, accountId, "100.00", null);

        ResponseEntity<Map> response = transfer(owner, accountNumber(accountId),
                accountNumber(accountId), "10.00", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("message").toString()).containsIgnoringCase("different");
        assertBalance(accountId, 100.00);
        assertThat(countHistory(accountId, "TRANSFER_OUT")).isEqualTo(0);
        assertThat(countHistory(accountId, "TRANSFER_IN")).isEqualTo(0);
    }

    @Test
    void unauthorizedSourceIsRejectedAsNotFound() {
        String owner = registerAndLogin(unique("tr_auth_owner"));
        String intruder = registerAndLogin(unique("tr_auth_intruder"));
        long sourceId = createAccountId(owner);
        long victimId = createAccountId(intruder);
        deposit(owner, sourceId, "100.00", null);
        String victimNumber = accountNumber(victimId);

        ResponseEntity<Map> response = transfer(intruder, accountNumber(sourceId),
                victimNumber, "10.00", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertBalance(sourceId, 100.00);
        assertBalance(victimId, 0.00);
        assertThat(countHistory(sourceId, "TRANSFER_OUT")).isEqualTo(0);
        assertThat(countHistory(victimId, "TRANSFER_IN")).isEqualTo(0);
    }

    @Test
    void frozenSourceRejectsTransfer() {
        String sourceOwner = registerAndLogin(unique("tr_fro_owner"));
        String destinationOwner = registerAndLogin(unique("tr_fro_dest"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);
        deposit(sourceOwner, sourceId, "100.00", null);
        setStatus(sourceId, "FROZEN");

        ResponseEntity<Map> response = transfer(sourceOwner, accountNumber(sourceId),
                accountNumber(destinationId), "10.00", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("message").toString()).contains("Source account is not active");
        assertBalance(sourceId, 100.00);
        assertBalance(destinationId, 0.00);
        assertThat(countHistory(sourceId, "TRANSFER_OUT")).isEqualTo(0);
        assertThat(countHistory(destinationId, "TRANSFER_IN")).isEqualTo(0);
    }

    @Test
    void closedDestinationRejectsTransfer() {
        String sourceOwner = registerAndLogin(unique("tr_clo_owner"));
        String destinationOwner = registerAndLogin(unique("tr_clo_dest"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);
        deposit(sourceOwner, sourceId, "100.00", null);
        setStatus(destinationId, "CLOSED");

        ResponseEntity<Map> response = transfer(sourceOwner, accountNumber(sourceId),
                accountNumber(destinationId), "10.00", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("message").toString()).contains("Destination account is not active");
        assertBalance(sourceId, 100.00);
        assertBalance(destinationId, 0.00);
        assertThat(countHistory(sourceId, "TRANSFER_OUT")).isEqualTo(0);
        assertThat(countHistory(destinationId, "TRANSFER_IN")).isEqualTo(0);
    }

    @Test
    void missingAccountsAreRejectedAsNotFound() {
        String owner = registerAndLogin(unique("tr_miss_owner"));
        long accountId = createAccountId(owner);

        ResponseEntity<Map> missingSource = transfer(owner, "KB000000000001",
                accountNumber(accountId), "10.00", null);
        ResponseEntity<Map> missingDestination = transfer(owner, accountNumber(accountId),
                "KB000000000001", "10.00", null);

        assertThat(missingSource.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(missingDestination.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertBalance(accountId, 0.00);
    }

    @Test
    void destinationHistoryInsertFailureRollsBackEntireTransfer() {
        String sourceOwner = registerAndLogin(unique("tr_rb_owner"));
        String destinationOwner = registerAndLogin(unique("tr_rb_dest"));
        long sourceId = createAccountId(sourceOwner);
        long destinationId = createAccountId(destinationOwner);
        deposit(sourceOwner, sourceId, "100.00", null);
        createRejectingTransferInTrigger();

        try {
            ResponseEntity<Map> response = transfer(sourceOwner, accountNumber(sourceId),
                    accountNumber(destinationId), "40.00", "FORCE_DEST_FAIL");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        } finally {
            dropRejectingTransferInTrigger();
        }

        assertBalance(sourceId, 100.00);
        assertBalance(destinationId, 0.00);
        assertThat(countHistory(sourceId, "TRANSFER_OUT")).isEqualTo(0);
        assertThat(countHistory(sourceId, "WITHDRAWAL")).isEqualTo(0);
        assertThat(countHistory(destinationId, "TRANSFER_IN")).isEqualTo(0);
    }

    private void createRejectingTransferInTrigger() {
        jdbc.getJdbcOperations().execute("""
                CREATE OR REPLACE FUNCTION reject_transfer_in() RETURNS trigger AS $$
                BEGIN
                    IF NEW.transaction_type = 'TRANSFER_IN' AND NEW.description = 'FORCE_DEST_FAIL' THEN
                        RAISE EXCEPTION 'forced destination insert failure';
                    END IF;
                    RETURN NEW;
                END;
                $$ LANGUAGE plpgsql;
                """);
        jdbc.getJdbcOperations().execute("""
                DROP TRIGGER IF EXISTS trg_reject_transfer_in ON transactions;
                CREATE TRIGGER trg_reject_transfer_in
                BEFORE INSERT ON transactions
                FOR EACH ROW EXECUTE FUNCTION reject_transfer_in();
                """);
    }

    private void dropRejectingTransferInTrigger() {
        jdbc.getJdbcOperations().execute("DROP TRIGGER IF EXISTS trg_reject_transfer_in ON transactions");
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

    private Map<String, Object> historyRow(long accountId, String type) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT reference_number, transaction_type, amount, balance_before, balance_after, "
                        + "related_account_id, description "
                        + "FROM transactions WHERE account_id = :accountId AND transaction_type = :type "
                        + "ORDER BY created_at DESC, id DESC",
                new MapSqlParameterSource("accountId", accountId).addValue("type", type));
        assertThat(rows).hasSizeGreaterThan(0);
        return rows.get(0);
    }

    private int countHistory(long accountId, String type) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions WHERE account_id = :accountId AND transaction_type = :type",
                new MapSqlParameterSource("accountId", accountId).addValue("type", type), Long.class);
        return count.intValue();
    }

    private void setStatus(long accountId, String status) {
        jdbc.update("UPDATE accounts SET status = :status WHERE id = :id",
                new MapSqlParameterSource("id", accountId).addValue("status", status));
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
        return rest.exchange("/api/transfers", HttpMethod.POST,
                new HttpEntity<>(body, bearerHeaders(token)), Map.class);
    }

    private ResponseEntity<Map> deposit(String token, long accountId, String amount, String description) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount", new BigDecimal(amount));
        if (description != null) {
            body.put("description", description);
        }
        return rest.exchange("/api/accounts/" + accountId + "/deposit", HttpMethod.POST,
                new HttpEntity<>(body, bearerHeaders(token)), Map.class);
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