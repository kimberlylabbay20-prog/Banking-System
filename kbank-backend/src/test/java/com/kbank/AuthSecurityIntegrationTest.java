package com.kbank;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthSecurityIntegrationTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final String JWT_SECRET =
            "phase14-known-jwt-secret-value-that-is-long-enough-for-hmac-sha-256";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = TestDatabase.postgres();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("security.jwt.secret", () -> JWT_SECRET);
    }

    @Autowired
    private TestRestTemplate rest;

    @Test
    void expiredTokenIsRejectedOnProtectedEndpoints() {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .subject("1")
                .issuer("kbank")
                .audience().add("kbank-api").and()
                .claim("role", "CUSTOMER")
                .claim("status", "ACTIVE")
                .issuedAt(Date.from(Instant.now().minusSeconds(3600)))
                .expiration(Date.from(Instant.now().minusSeconds(1800)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        ResponseEntity<Map> response = get("/api/me", expired);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).doesNotContainKey("id");
        assertThat(response.getBody()).doesNotContainKey("username");
    }

    @Test
    void tokenWithWrongAudienceIsRejected() {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .subject("1")
                .issuer("kbank")
                .audience().add("wrong-audience").and()
                .claim("role", "CUSTOMER")
                .claim("status", "ACTIVE")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        ResponseEntity<Map> response = get("/api/me", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void invalidRegistrationDataIsRejectedWithValidationDetails() {
        String suffix = "val_" + SEQUENCE.incrementAndGet();
        Map<String, Object> body = new HashMap<>();
        body.put("username", "ab");
        body.put("email", "not-an-email");
        body.put("password", "short");
        body.put("firstName", "Test");
        body.put("lastName", "User");

        ResponseEntity<Map> response = post("/api/auth/register", body, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> responseBody = response.getBody();
        assertThat(responseBody.get("message")).isEqualTo("Validation failed");
        assertThat(((java.util.List<?>) responseBody.get("errors"))).isNotEmpty();
        assertThat(responseBody).doesNotContainKey("token");
        assertThat(responseBody).doesNotContainKey("password");
    }

    @Test
    void loginFailureDoesNotExposeInternalDetails() {
        String username = "noleak_" + SEQUENCE.incrementAndGet();
        register(username, username + "@example.com", "Password1!");

        ResponseEntity<String> raw = rest.exchange("/api/auth/login", HttpMethod.POST,
                new HttpEntity<>(Map.of("username", username, "password", "WrongPass123!")), String.class);

        assertThat(raw.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = raw.getBody().toLowerCase();
        assertThat(body).contains("Invalid username or password".toLowerCase());
        assertThat(body).doesNotContain("passwordHash".toLowerCase());
        assertThat(body).doesNotContain("stacktrace");
        assertThat(body).doesNotContain("badcredentialsexception");
        assertThat(body).doesNotContain("$2a$");
        assertThat(body).doesNotContain("at com.kbank");
    }

    @Test
    void customerResponsesNeverExposeSensitiveFields() {
        String username = "safe_" + SEQUENCE.incrementAndGet();
        ResponseEntity<String> registered = rest.exchange("/api/auth/register", HttpMethod.POST,
                new HttpEntity<>(registerBody(username)),
                String.class);
        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertRawSafe(registered.getBody());

        ResponseEntity<Map> loginResponse = post("/api/auth/login",
                Map.of("username", username, "password", "Password1!"), null);
        assertThat(loginResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = loginResponse.getBody().get("token").toString();

        assertRawSafe(rest.exchange("/api/auth/login", HttpMethod.POST,
                new HttpEntity<>(Map.of("username", username, "password", "Password1!")), String.class).getBody());
        assertRawSafe(rest.exchange("/api/customers/me", HttpMethod.GET,
                new HttpEntity<>(null, bearerHeaders(token)), String.class).getBody());
        assertRawSafe(rest.exchange("/api/me", HttpMethod.GET,
                new HttpEntity<>(null, bearerHeaders(token)), String.class).getBody());
    }

    private void assertRawSafe(String raw) {
        String lowered = raw.toLowerCase();
        assertThat(lowered).as(raw).doesNotContain("password");
        assertThat(lowered).doesNotContain("passwordhash");
        assertThat(lowered).doesNotContain("$2a$");
        assertThat(lowered).doesNotContain("$2b$");
        assertThat(lowered).doesNotContain("jwt.");
    }

    private Map<String, Object> registerBody(String username) {
        Map<String, Object> body = new HashMap<>();
        body.put("username", username);
        body.put("email", username + "@example.com");
        body.put("password", "Password1!");
        body.put("firstName", "Test");
        body.put("middleName", "M");
        body.put("lastName", "User");
        body.put("phone", "1234567890");
        body.put("address", "Test Address");
        return body;
    }

    private ResponseEntity<Map> register(String username, String email, String password) {
        Map<String, Object> body = registerBody(username);
        body.put("email", email);
        body.put("password", password);
        return post("/api/auth/register", body, null);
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