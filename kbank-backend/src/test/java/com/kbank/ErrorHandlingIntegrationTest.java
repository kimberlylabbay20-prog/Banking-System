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
import org.springframework.http.MediaType;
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

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ErrorHandlingIntegrationTest {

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
    void malformedJsonReturnsBadRequestWithSafeMessage() {
        String malformedJson = "{\"username\":";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> raw = rest.exchange("/api/auth/login", HttpMethod.POST,
                new HttpEntity<>(malformedJson, headers), String.class);

        assertThat(raw.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        String body = raw.getBody().toLowerCase();
        assertThat(body).contains("malformed request body");
        assertThat(body).doesNotContain("exception");
        assertThat(body).doesNotContain("stacktrace");
        assertThat(body).doesNotContain("at com.kbank");
    }

    @Test
    void nonNumericPathVariableReturnsBadRequest() {
        String token = registerAndLogin(unique("err_asset"));

        ResponseEntity<Map> response = get("/api/accounts/abc", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("message")).isEqualTo("Invalid request parameter");
    }

    @Test
    void nonNumericQueryParameterReturnsBadRequest() {
        String owner = registerAndLogin(unique("err_owner"));
        long accountId = createAccountId(owner);

        ResponseEntity<Map> response = get("/api/accounts/" + accountId + "/transactions?page=abc", owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("message")).isEqualTo("Invalid request parameter");
    }

    @Test
    void unknownEndpointReturnsNotFoundForAuthenticatedCustomers() {
        String token = registerAndLogin(unique("err_route"));

        ResponseEntity<Map> response = get("/api/nonexistent-route", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().get("message")).isEqualTo("Resource not found");
    }

    @Test
    void unsupportedContentTypeReturnsUnsupportedMediaType() {
        String token = registerAndLogin(unique("err_media"));
        long accountId = createAccountId(token);

        HttpHeaders headers = bearerHeaders(token);
        headers.setContentType(MediaType.TEXT_PLAIN);

        ResponseEntity<Map> response = rest.exchange("/api/accounts/" + accountId + "/deposit",
                HttpMethod.POST, new HttpEntity<>("100.00", headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getBody().get("message")).isEqualTo("Unsupported media type");
    }

    @Test
    void unsupportedHttpMethodReturnsMethodNotAllowed() {
        String token = registerAndLogin(unique("err_method"));

        ResponseEntity<Map> response = rest.exchange("/api/accounts", HttpMethod.DELETE,
                new HttpEntity<>(null, bearerHeaders(token)), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody().get("message")).isEqualTo("Method not allowed");
    }

    @Test
    void unexpectedServerErrorReturnsGenericSafeBody() {
        String token = registerAndLogin(unique("err_500"));
        long accountId = createAccountId(token);
        createRejectingDepositTrigger();

        try {
            ResponseEntity<String> raw = rest.exchange("/api/accounts/" + accountId + "/deposit",
                    HttpMethod.POST,
                    new HttpEntity<>(Map.of("amount", new BigDecimal("100.00"), "description", "TRIGGER_FAIL"),
                            bearerHeaders(token)),
                    String.class);

            assertThat(raw.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(raw.getBody().toLowerCase()).contains("internal server error");
            assertThat(raw.getBody().toLowerCase()).doesNotContain("stacktrace");
            assertThat(raw.getBody().toLowerCase()).doesNotContain("plpgsql");
            assertThat(raw.getBody().toLowerCase()).doesNotContain("at com.kbank");
        } finally {
            dropRejectingDepositTrigger();
        }
        assertBalance(accountId, 0.00);
    }

    @Test
    void unauthorizedAndForbiddenResponsesDoNotExposeDetails() {
        String token = registerAndLogin(unique("err_http"));

        ResponseEntity<String> unauthorized = rest.exchange("/api/me", HttpMethod.GET,
                HttpEntity.EMPTY, String.class);
        assertThat(unauthorized.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unauthorized.getBody().toLowerCase()).doesNotContain("password");
        assertThat(unauthorized.getBody().toLowerCase()).doesNotContain("exception");
        assertThat(unauthorized.getBody().toLowerCase()).doesNotContain("jwt.");

        ResponseEntity<String> forbidden = rest.exchange("/api/admin/customers", HttpMethod.GET,
                new HttpEntity<>(null, bearerHeaders(token)), String.class);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        String forbiddenBody = forbidden.getBody().toLowerCase();
        assertThat(forbiddenBody).contains("Access denied".toLowerCase());
        assertThat(forbiddenBody).doesNotContain("password");
        assertThat(forbiddenBody).doesNotContain("stacktrace");
        assertThat(forbiddenBody).doesNotContain("at com.kbank");
    }

    private void createRejectingDepositTrigger() {
        jdbc.getJdbcOperations().execute("""
                CREATE OR REPLACE FUNCTION reject_error_test() RETURNS trigger AS $$
                BEGIN
                    IF NEW.description = 'TRIGGER_FAIL' THEN
                        RAISE EXCEPTION 'forced server error';
                    END IF;
                    RETURN NEW;
                END;
                $$ LANGUAGE plpgsql;
                """);
        jdbc.getJdbcOperations().execute("""
                DROP TRIGGER IF EXISTS trg_reject_error_test ON transactions;
                CREATE TRIGGER trg_reject_error_test
                BEFORE INSERT ON transactions
                FOR EACH ROW EXECUTE FUNCTION reject_error_test();
                """);
    }

    private void dropRejectingDepositTrigger() {
        jdbc.getJdbcOperations().execute("DROP TRIGGER IF EXISTS trg_reject_error_test ON transactions");
    }

    private void assertBalance(long accountId, double expected) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT balance FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", accountId));
        assertThat(((Number) row.get("balance")).doubleValue()).isEqualTo(expected);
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

    private ResponseEntity<Map> get(String path, String token) {
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(null, bearerHeaders(token)), Map.class);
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