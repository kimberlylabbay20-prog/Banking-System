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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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
class AdminIntegrationTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final String ADMIN_PASSWORD = "AdminPass1!";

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
    void adminEndpointsRequireAuthentication() {
        assertThat(get("/api/admin/customers", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/admin/accounts", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/admin/accounts/1", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/admin/transactions", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(put("/api/admin/accounts/1/freeze", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(put("/api/admin/accounts/1/unfreeze", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(put("/api/admin/accounts/1/close", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void customerRoleIsForbiddenOnAdminEndpoints() {
        String token = registerAndLogin(unique("adm_forbid"));

        assertThat(get("/api/admin/customers", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/api/admin/accounts", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/api/admin/accounts/1", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/api/admin/transactions", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(put("/api/admin/accounts/1/freeze", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(put("/api/admin/accounts/1/unfreeze", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(put("/api/admin/accounts/1/close", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void adminCanListCustomers() {
        String admin = adminToken();
        String username = unique("adm_cust");
        registerAndLogin(username);

        ResponseEntity<Map[]> response = rest.exchange("/api/admin/customers", HttpMethod.GET,
                new HttpEntity<>(null, bearerHeaders(admin)), Map[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> customers = List.of(response.getBody());
        assertThat(customers).anySatisfy(customer -> {
            assertThat(customer.get("username")).isEqualTo(username);
            assertThat(customer.get("status")).isEqualTo("ACTIVE");
        });
    }

    @Test
    void adminCanListAccounts() {
        String admin = adminToken();
        String owner = registerAndLogin(unique("adm_acct"));
        long accountId = createAccount(owner);
        deposit(owner, accountId, "50.00");

        ResponseEntity<Map[]> response = rest.exchange("/api/admin/accounts", HttpMethod.GET,
                new HttpEntity<>(null, bearerHeaders(admin)), Map[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> accounts = List.of(response.getBody());
        assertThat(accounts).anySatisfy(account -> {
            assertThat(((Number) account.get("id")).longValue()).isEqualTo(accountId);
            assertThat(account.get("status")).isEqualTo("ACTIVE");
            assertThat(account.get("accountNumber")).isNotNull();
            assertThat(account.get("customerFirstName")).isEqualTo("Test");
        });
    }

    @Test
    void adminCanViewOneAccountAndMissingAccountReturnsNotFound() {
        String admin = adminToken();
        String owner = registerAndLogin(unique("adm_view"));
        long accountId = createAccount(owner);
        deposit(owner, accountId, "12.50");

        ResponseEntity<Map> detail = get("/api/admin/accounts/" + accountId, admin);

        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) detail.getBody().get("id")).longValue()).isEqualTo(accountId);
        assertThat(((Number) detail.getBody().get("balance")).doubleValue()).isEqualTo(12.50);
        assertThat(detail.getBody().get("status")).isEqualTo("ACTIVE");

        assertThat(get("/api/admin/accounts/999999", admin).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void adminCanListTransactionsWithPaginationAndPageSizeCap() {
        String admin = adminToken();
        String owner = registerAndLogin(unique("adm_tx"));
        long accountId = createAccount(owner);
        deposit(owner, accountId, "25.00");
        deposit(owner, accountId, "5.00");

        ResponseEntity<Map> response = get("/api/admin/transactions?page=0&size=20", admin);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(((Number) body.get("totalElements")).longValue()).isGreaterThanOrEqualTo(2);
        assertThat(((Number) body.get("page")).intValue()).isEqualTo(0);
        assertThat(((Number) body.get("size")).intValue()).isEqualTo(20);
        List<Map<String, Object>> transactions = (List<Map<String, Object>>) body.get("transactions");
        assertThat(transactions).anySatisfy(transaction ->
                assertThat(((Number) transaction.get("accountId")).longValue()).isEqualTo(accountId));
        assertThat(transactions).anySatisfy(transaction ->
                assertThat(transaction.get("transactionType")).isEqualTo("DEPOSIT"));

        ResponseEntity<Map> capped = get("/api/admin/transactions?page=0&size=500", admin);
        assertThat(capped.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) capped.getBody().get("size")).intValue()).isEqualTo(100);
    }

    @Test
    void adminFreezeUnfreezeCloseChangesStatusOnlyWithoutTouchingBalanceOrHistory() {
        String admin = adminToken();
        String owner = registerAndLogin(unique("adm_frz"));
        long accountId = createAccount(owner);
        deposit(owner, accountId, "75.50");

        ResponseEntity<Map> frozen = put("/api/admin/accounts/" + accountId + "/freeze", admin);
        assertThat(frozen.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(frozen.getBody().get("status")).isEqualTo("FROZEN");
        assertThat(accountStatus(accountId)).isEqualTo("FROZEN");
        assertThat(balance(accountId)).isEqualTo(75.50);
        assertThat(historyCount(accountId)).isEqualTo(1);

        assertThat(deposit(owner, accountId, "10.00").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(put("/api/admin/accounts/" + accountId + "/freeze", admin).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<Map> active = put("/api/admin/accounts/" + accountId + "/unfreeze", admin);
        assertThat(active.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(active.getBody().get("status")).isEqualTo("ACTIVE");
        assertThat(accountStatus(accountId)).isEqualTo("ACTIVE");
        assertThat(balance(accountId)).isEqualTo(75.50);
        assertThat(historyCount(accountId)).isEqualTo(1);

        assertThat(put("/api/admin/accounts/" + accountId + "/unfreeze", admin).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(deposit(owner, accountId, "10.00").getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> closed = put("/api/admin/accounts/" + accountId + "/close", admin);
        assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(closed.getBody().get("status")).isEqualTo("CLOSED");
        assertThat(accountStatus(accountId)).isEqualTo("CLOSED");
        assertThat(balance(accountId)).isEqualTo(85.50);
        assertThat(historyCount(accountId)).isEqualTo(2);

        assertThat(put("/api/admin/accounts/" + accountId + "/close", admin).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void closedAccountsCannotBeReopenedOrFrozen() {
        String admin = adminToken();
        String owner = registerAndLogin(unique("adm_closed"));
        long accountId = createAccount(owner);
        deposit(owner, accountId, "40.00");

        assertThat(put("/api/admin/accounts/" + accountId + "/close", admin).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(accountStatus(accountId)).isEqualTo("CLOSED");
        assertThat(balance(accountId)).isEqualTo(40.00);
        assertThat(historyCount(accountId)).isEqualTo(1);

        ResponseEntity<Map> reopen = put("/api/admin/accounts/" + accountId + "/unfreeze", admin);
        assertThat(reopen.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(reopen.getBody().get("message").toString()).containsIgnoringCase("reopen");

        ResponseEntity<Map> frozen = put("/api/admin/accounts/" + accountId + "/freeze", admin);
        assertThat(frozen.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(accountStatus(accountId)).isEqualTo("CLOSED");
        assertThat(historyCount(accountId)).isEqualTo(1);
    }

    @Test
    void missingAccountOnStatusChangeReturnsNotFound() {
        String admin = adminToken();
        assertThat(put("/api/admin/accounts/999999/freeze", admin).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(put("/api/admin/accounts/999999/unfreeze", admin).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(put("/api/admin/accounts/999999/close", admin).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void adminEndpointsDoNotExposeSensitiveFields() {
        String admin = adminToken();
        String owner = registerAndLogin(unique("adm_sec"));
        long accountId = createAccount(owner);
        deposit(owner, accountId, "30.00");
        withdraw(owner, accountId, "10.00");

        assertSafe("/api/admin/customers", admin);
        assertSafe("/api/admin/accounts", admin);
        assertSafe("/api/admin/accounts/" + accountId, admin);
        assertSafe("/api/admin/transactions", admin);
    }

    @Test
    void customerCannotSelfAssignAdminRole() {
        String username = unique("adm_self");
        Map<String, Object> body = new HashMap<>();
        body.put("username", username);
        body.put("email", username + "@example.com");
        body.put("password", "Password1!");
        body.put("firstName", "Test");
        body.put("lastName", "User");
        body.put("role", "ADMIN");
        body.put("status", "ADMIN");

        ResponseEntity<Map> registered = post("/api/auth/register", body, null);

        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(userRole(username)).isEqualTo("CUSTOMER");

        String token = login(username, "Password1!");
        assertThat(token).isNotBlank();
        assertThat(get("/api/admin/customers", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private void assertSafe(String path, String token) {
        HttpEntity<Void> entity = new HttpEntity<>(null, bearerHeaders(token));
        ResponseEntity<String> response = rest.exchange(path, HttpMethod.GET, entity, String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        String raw = response.getBody().toLowerCase();
        assertThat(raw).doesNotContain("password");
        assertThat(raw).doesNotContain("passwordhash");
        assertThat(raw).doesNotContain("\"secret\"");
        assertThat(raw).doesNotContain("$2a$");
        assertThat(raw).doesNotContain("$2b$");
    }

    private String userRole(String username) {
        return jdbc.queryForObject("SELECT role FROM users WHERE username = :username",
                new MapSqlParameterSource("username", username), String.class);
    }

    private String accountStatus(long accountId) {
        return jdbc.queryForObject("SELECT status FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId), String.class);
    }

    private double balance(long accountId) {
        BigDecimal balance = jdbc.queryForObject("SELECT balance FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId), BigDecimal.class);
        return balance.doubleValue();
    }

    private int historyCount(long accountId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions WHERE account_id = :accountId",
                new MapSqlParameterSource("accountId", accountId), Long.class);
        return count.intValue();
    }

    private String adminToken() {
        String username = unique("adm_root");
        jdbc.update("""
                        INSERT INTO users (username, email, password_hash, role, status)
                        VALUES (:username, :email, :passwordHash, 'ADMIN', 'ACTIVE')
                        """,
                new MapSqlParameterSource()
                        .addValue("username", username)
                        .addValue("email", "root_" + username + "@example.com")
                        .addValue("passwordHash", new BCryptPasswordEncoder().encode(ADMIN_PASSWORD)));
        String token = login(username, ADMIN_PASSWORD);
        assertThat(token).isNotBlank();
        return token;
    }

    private long createAccount(String token) {
        ResponseEntity<Map> response = post("/api/accounts", Map.of("accountType", "SAVINGS"), token);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return ((Number) response.getBody().get("id")).longValue();
    }

    private ResponseEntity<Map> deposit(String token, long accountId, String amount) {
        return post("/api/accounts/" + accountId + "/deposit",
                Map.of("amount", new BigDecimal(amount)), token);
    }

    private ResponseEntity<Map> withdraw(String token, long accountId, String amount) {
        return post("/api/accounts/" + accountId + "/withdraw",
                Map.of("amount", new BigDecimal(amount)), token);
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
        return login(username, "Password1!");
    }

    private String login(String username, String password) {
        ResponseEntity<Map> response = post("/api/auth/login",
                Map.of("username", username, "password", password), null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody().get("token").toString();
    }

    private ResponseEntity<Map> get(String path, String token) {
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(null, bearerHeaders(token)), Map.class);
    }

    private ResponseEntity<Map> put(String path, String token) {
        return rest.exchange(path, HttpMethod.PUT, new HttpEntity<>(null, bearerHeaders(token)), Map.class);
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