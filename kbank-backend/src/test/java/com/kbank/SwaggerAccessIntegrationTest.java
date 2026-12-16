package com.kbank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SwaggerAccessIntegrationTest {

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
    void swaggerUiIndexIsPubliclyAccessible() {
        ResponseEntity<String> response = rest.exchange("/swagger-ui/index.html", HttpMethod.GET,
                null, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsIgnoringCase("swagger ui");
    }

    @Test
    void legacySwaggerUiPathIsNotBlockedBySecurity() {
        ResponseEntity<String> response = rest.exchange("/swagger-ui.html", HttpMethod.GET,
                null, String.class);

        assertThat(response.getStatusCode().is2xxSuccessful()
                || response.getStatusCode().is3xxRedirection()).isTrue();
    }

    @Test
    void openApiJsonIsPubliclyAccessible() {
        ResponseEntity<String> response = rest.exchange("/v3/api-docs", HttpMethod.GET,
                null, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"openapi\"");
    }

    @Test
    void protectedEndpointsStillRequireAuthentication() {
        ResponseEntity<String> response = rest.exchange("/api/me", HttpMethod.GET,
                null, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).contains("Authentication required");
    }

    @Test
    void adminEndpointsStillRequireAuthentication() {
        ResponseEntity<String> response = rest.exchange("/api/admin/accounts", HttpMethod.GET,
                null, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}