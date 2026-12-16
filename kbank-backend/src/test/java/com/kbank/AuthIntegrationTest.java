package com.kbank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpEntity;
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

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthIntegrationTest {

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
    void successfulRegistrationCreatesCustomerWithHashedPassword() {
        String suffix = "ok_" + SEQUENCE.incrementAndGet();
        String username = "reg_" + suffix;
        String email = "reg_" + suffix + "@example.com";

        ResponseEntity<Map> response = register(username, email, "Password1!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("token")).isNotNull();
        assertThat(body.get("tokenType")).isEqualTo("Bearer");

        Map<String, Object> user = jdbc.queryForMap(
                "SELECT username, email, password_hash, role, status FROM users WHERE username = :username",
                new MapSqlParameterSource("username", username));

        assertThat(user.get("username")).isEqualTo(username);
        assertThat(user.get("email")).isEqualTo(email);
        assertThat(user.get("role")).isEqualTo("CUSTOMER");
        assertThat(user.get("status")).isEqualTo("ACTIVE");
        assertThat(user.get("password_hash")).isNotNull()
                .isNotEqualTo("Password1!")
                .asString().startsWith("$2");

        Map<String, Object> customer = jdbc.queryForMap(
                "SELECT user_id, first_name, last_name FROM customers WHERE user_id = (SELECT id FROM users WHERE username = :username)",
                new MapSqlParameterSource("username", username));
        assertThat(customer.get("first_name")).isEqualTo("Test");
        assertThat(customer.get("last_name")).isEqualTo("User");
    }

    @Test
    void duplicateUsernameReturnsConflict() {
        String suffix = "du_" + SEQUENCE.incrementAndGet();
        String username = "dup_" + suffix;
        register(username, "first_" + suffix + "@example.com", "Password1!");

        ResponseEntity<Map> response = register(username, "other_" + suffix + "@example.com", "Password1!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat((String) response.getBody().get("message")).containsIgnoringCase("username");
    }

    @Test
    void duplicateEmailReturnsConflict() {
        String suffix = "de_" + SEQUENCE.incrementAndGet();
        String email = "dupemail_" + suffix + "@example.com";
        register("first_" + suffix, email, "Password1!");

        ResponseEntity<Map> response = register("second_" + suffix, email, "Password1!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat((String) response.getBody().get("message")).containsIgnoringCase("email");
    }

    @Test
    void successfulLoginReturnsToken() {
        String suffix = "li_" + SEQUENCE.incrementAndGet();
        String username = "login_" + suffix;
        register(username, "login_" + suffix + "@example.com", "Password1!");

        ResponseEntity<Map> response = login(username, "Password1!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((String) response.getBody().get("token")).isNotBlank();
        assertThat(response.getBody().get("tokenType")).isEqualTo("Bearer");
    }

    @Test
    void loginWithInvalidPasswordReturnsUnauthorized() {
        String suffix = "ip_" + SEQUENCE.incrementAndGet();
        String username = "badpwd_" + suffix;
        register(username, "badpwd_" + suffix + "@example.com", "Password1!");

        ResponseEntity<Map> response = login(username, "WrongPass123!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).doesNotContainKey("token");
    }

    @Test
    void loginWithUnknownUsernameReturnsUnauthorizedWithoutToken() {
        ResponseEntity<Map> response = login("unknown_" + SEQUENCE.incrementAndGet(), "Password1!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).doesNotContainKey("token");
    }

    @Test
    void typingMasterAdminUsernameWithoutValidCredentialsDoesNotGrantAdmin() {
        ResponseEntity<Map> response = login("kbank_master", "wrong-" + SEQUENCE.incrementAndGet());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).doesNotContainKey("token");
        assertThat(response.getBody()).doesNotContainKey("role");
    }

    @Test
    void protectedEndpointWithoutTokenReturnsUnauthorized() {
        ResponseEntity<Map> response = get("/api/me", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).doesNotContainKey("id");
    }

    @Test
    void protectedEndpointWithInvalidTokenReturnsUnauthorized() {
        ResponseEntity<Map> response = get("/api/me", "not.a.valid.token");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedEndpointWithValidTokenReturnsCustomerIdentityFromContext() {
        String suffix = "me_" + SEQUENCE.incrementAndGet();
        String username = "me_" + suffix;
        String token = register(username, "me_" + suffix + "@example.com", "Password1!")
                .getBody().get("token").toString();

        ResponseEntity<Map> response = get("/api/me", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body.get("username")).isEqualTo(username);
        assertThat(body.get("role")).isEqualTo("CUSTOMER");
        assertThat(body.get("status")).isEqualTo("ACTIVE");
        assertThat(body).doesNotContainKey("password");
        assertThat(body).doesNotContainKey("passwordHash");
        assertThat(body).doesNotContainKey("secret");
    }

    @Test
    void adminEndpointWithoutTokenReturnsUnauthorized() {
        ResponseEntity<Map> response = get("/api/admin/resource", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void customerRoleIsDeniedOnAdminEndpoints() {
        String suffix = "ad_" + SEQUENCE.incrementAndGet();
        String token = register("customer_" + suffix, "customer_" + suffix + "@example.com", "Password1!")
                .getBody().get("token").toString();

        ResponseEntity<Map> response = get("/api/admin/resource", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void inactiveUserIsRejectedOnLogin() {
        String suffix = "in_" + SEQUENCE.incrementAndGet();
        String username = "inactive_" + suffix;
        register(username, "inactive_" + suffix + "@example.com", "Password1!");

        jdbc.update("UPDATE users SET status = 'INACTIVE' WHERE username = :username",
                new MapSqlParameterSource("username", username));

        ResponseEntity<Map> response = login(username, "Password1!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).doesNotContainKey("token");
    }

    @Test
    void lockedUserIsRejectedOnLogin() {
        String suffix = "lo_" + SEQUENCE.incrementAndGet();
        String username = "locked_" + suffix;
        register(username, "locked_" + suffix + "@example.com", "Password1!");

        jdbc.update("UPDATE users SET status = 'LOCKED' WHERE username = :username",
                new MapSqlParameterSource("username", username));

        ResponseEntity<Map> response = login(username, "Password1!");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).doesNotContainKey("token");
    }

    private ResponseEntity<Map> register(String username, String email, String password) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("username", username);
        body.put("email", email);
        body.put("password", password);
        body.put("firstName", "Test");
        body.put("middleName", "M");
        body.put("lastName", "User");
        body.put("phone", "1234567890");
        body.put("address", "Test Address");
        return post("/api/auth/register", body);
    }

    private ResponseEntity<Map> login(String username, String password) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("username", username);
        body.put("password", password);
        return post("/api/auth/login", body);
    }

    private ResponseEntity<Map> post(String path, Object body) {
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body), Map.class);
    }

    private ResponseEntity<Map> get(String path, String token) {
        org.springframework.http.HttpHeaders headers = token == null ? null : createHeaders(token);
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<Void>(null, headers), Map.class);
    }

    private org.springframework.http.HttpHeaders createHeaders(String token) {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}