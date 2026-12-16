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

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccountIntegrationTest {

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
    void createAccountReturnsCreatedWithDefaultsAndIgnoresClientChosenFields() {
        String token = registerAndLogin(unique("acct_owner_1"));

        Map<String, Object> body = new HashMap<>();
        body.put("accountType", "SAVINGS");
        body.put("balance", 999.99);
        body.put("status", "CLOSED");
        body.put("customerId", 123456L);
        body.put("id", 777L);

        ResponseEntity<Map> response = post("/api/accounts", body, token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> account = response.getBody();
        assertThat(account).isNotNull();
        assertThat(account.get("accountType")).isEqualTo("SAVINGS");
        assertThat(account.get("status")).isEqualTo("ACTIVE");
        assertThat(((Number) account.get("balance")).doubleValue()).isEqualTo(0.00);
        assertThat(account.get("accountNumber")).isNotNull();
        assertThat(account.get("id")).isNotNull();

        Map<String, Object> stored = jdbc.queryForMap(
                "SELECT customer_id, balance, status FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", ((Number) account.get("id")).longValue()));
        assertThat(((Number) stored.get("balance")).doubleValue()).isEqualTo(0.00);
        assertThat(stored.get("status")).isEqualTo("ACTIVE");
    }

    @Test
    void accountNumberIsGeneratedAndNotTheDatabaseId() {
        String token = registerAndLogin(unique("acct_owner_2"));

        Map<String, Object> created = post("/api/accounts", Map.of("accountType", "CHECKING"), token).getBody();

        long id = ((Number) created.get("id")).longValue();
        String accountNumber = created.get("accountNumber").toString();
        assertThat(accountNumber).isNotEqualTo(String.valueOf(id));
        assertThat(accountNumber.length()).isLessThanOrEqualTo(20);
        assertThat(accountNumber).matches("^KB[0-9]{12}$");
    }

    @Test
    void createAccountWithInvalidAccountTypeReturnsBadRequest() {
        String token = registerAndLogin(unique("acct_owner_3"));

        ResponseEntity<Map> response = post("/api/accounts", Map.of("accountType", "MUTUAL"), token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createAccountMissingAccountTypeReturnsBadRequest() {
        String token = registerAndLogin(unique("acct_owner_4"));

        ResponseEntity<Map> response = post("/api/accounts", Map.of(), token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void listAccountsReturnsOnlyOwnedAccounts() {
        String token = registerAndLogin(unique("acct_owner_5"));
        post("/api/accounts", Map.of("accountType", "SAVINGS"), token);
        post("/api/accounts", Map.of("accountType", "CHECKING"), token);

        ResponseEntity<Map[]> response = rest.exchange("/api/accounts", HttpMethod.GET,
                new HttpEntity<Void>(null, bearerHeaders(token)), Map[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(2);
    }

    @Test
    void accountDetailReturnsOwnedAccount() {
        String token = registerAndLogin(unique("acct_owner_6"));
        long accountId = createAccountId(token, "SAVINGS");

        ResponseEntity<Map> response = get("/api/accounts/" + accountId, token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) response.getBody().get("id")).longValue()).isEqualTo(accountId);
        assertThat(response.getBody().get("accountType")).isEqualTo("SAVINGS");
    }

    @Test
    void accountBalanceReturnsOwnedAccountBalance() {
        String token = registerAndLogin(unique("acct_owner_7"));
        long accountId = createAccountId(token, "SAVINGS");

        ResponseEntity<Map> response = get("/api/accounts/" + accountId + "/balance", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) response.getBody().get("accountId")).longValue()).isEqualTo(accountId);
        assertThat(((Number) response.getBody().get("balance")).doubleValue()).isEqualTo(0.00);
    }

    @Test
    void accountDetailOfAnotherCustomerReturnsNotFound() {
        String ownerToken = registerAndLogin(unique("acct_owner_8"));
        long accountId = createAccountId(ownerToken, "SAVINGS");

        String otherToken = registerAndLogin(unique("acct_intruder_1"));

        ResponseEntity<Map> detail = get("/api/accounts/" + accountId, otherToken);
        ResponseEntity<Map> balance = get("/api/accounts/" + accountId + "/balance", otherToken);

        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(balance.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void accountsEndpointsRequireAuthentication() {
        ResponseEntity<Map> list = get("/api/accounts", null);
        ResponseEntity<Map> detail = get("/api/accounts/1", null);

        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(detail.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void customerProfileReturnsAuthenticatedProfile() {
        String token = registerAndLogin(unique("cprof_1"));

        ResponseEntity<Map> response = get("/api/customers/me", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("firstName")).isEqualTo("Test");
        assertThat(response.getBody().get("lastName")).isEqualTo("User");
        assertThat(response.getBody().get("userId")).isNotNull();
    }

    @Test
    void updateCustomerProfileChangesProfileAndCannotChangeRoleOrPassword() {
        String username = unique("cprof_2");
        String token = registerAndLogin(username);

        Map<String, Object> body = new HashMap<>();
        body.put("firstName", "NewFirst");
        body.put("middleName", "NewMiddle");
        body.put("lastName", "NewLast");
        body.put("phone", "9876543210");
        body.put("address", "New Address");
        body.put("role", "ADMIN");
        body.put("status", "LOCKED");
        body.put("password", "HackedPass1!");

        ResponseEntity<Map> response = put("/api/customers/me", body, token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("firstName")).isEqualTo("NewFirst");
        assertThat(response.getBody().get("lastName")).isEqualTo("NewLast");
        assertThat(response.getBody()).doesNotContainKey("role");
        assertThat(response.getBody()).doesNotContainKey("status");
        assertThat(response.getBody()).doesNotContainKey("password");

        Map<String, Object> user = jdbc.queryForMap(
                "SELECT role, status FROM users WHERE username = :username",
                new MapSqlParameterSource("username", username));
        assertThat(user.get("role")).isEqualTo("CUSTOMER");
        assertThat(user.get("status")).isEqualTo("ACTIVE");
    }

    private long createAccountId(String token, String accountType) {
        Map<String, Object> body = post("/api/accounts", Map.of("accountType", accountType), token).getBody();
        return ((Number) body.get("id")).longValue();
    }

    private String unique(String base) {
        return base + "_" + SEQUENCE.incrementAndGet();
    }

    private String registerAndLogin(String username) {
        String email = username + "@example.com";
        Map<String, Object> body = new HashMap<>();
        body.put("username", username);
        body.put("email", email);
        body.put("password", "Password1!");
        body.put("firstName", "Test");
        body.put("middleName", "M");
        body.put("lastName", "User");
        body.put("phone", "1234567890");
        body.put("address", "Test Address");
        ResponseEntity<Map> register = post("/api/auth/register", body, null);
        assertThat(register.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        Map<String, Object> login = post("/api/auth/login",
                Map.of("username", username, "password", "Password1!"), null).getBody();
        return login.get("token").toString();
    }

    private ResponseEntity<Map> post(String path, Object body, String token) {
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, bearerHeaders(token)), Map.class);
    }

    private ResponseEntity<Map> put(String path, Object body, String token) {
        return rest.exchange(path, HttpMethod.PUT, new HttpEntity<>(body, bearerHeaders(token)), Map.class);
    }

    private ResponseEntity<Map> get(String path, String token) {
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<Void>(null, bearerHeaders(token)), Map.class);
    }

    private HttpHeaders bearerHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return headers;
    }
}