package com.kbank;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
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

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccountOwnershipIntegrationTest {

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
    void customerCannotSpoofAnotherCustomersOwnershipWhenCreatingAccount() {
        String owner = registerAndLogin(unique("spoof_owner"));
        String victim = registerAndLogin(unique("spoof_victim"));
        long ownerCustomerId = customerIdOf(owner);
        long victimCustomerId = customerIdOf(victim);

        assertThat(ownerCustomerId).isNotEqualTo(victimCustomerId);

        Map<String, Object> body = new HashMap<>();
        body.put("accountType", "SAVINGS");
        body.put("customerId", victimCustomerId);
        body.put("ownerId", victimCustomerId);
        body.put("userId", victimCustomerId);
        body.put("balance", new BigDecimal("99999.99"));
        body.put("status", "FROZEN");
        body.put("id", 424242);

        ResponseEntity<Map> response = post("/api/accounts", body, owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        long createdId = ((Number) response.getBody().get("id")).longValue();

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT customer_id, balance, status, account_type FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", createdId));

        assertThat(((Number) row.get("customer_id")).longValue()).isEqualTo(ownerCustomerId);
        assertThat(((Number) row.get("balance")).doubleValue()).isEqualTo(0.00);
        assertThat(row.get("status")).isEqualTo("ACTIVE");
        assertThat(row.get("account_type")).isEqualTo("SAVINGS");
    }

    private long customerIdOf(String token) {
        ResponseEntity<Map> profile = get("/api/customers/me", token);
        assertThat(profile.getStatusCode()).isEqualTo(HttpStatus.OK);
        return ((Number) profile.getBody().get("id")).longValue();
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