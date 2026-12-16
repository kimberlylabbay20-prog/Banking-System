package com.kbank;

import com.kbank.service.DiditApiClient;
import com.kbank.service.DiditWebhookSignatureVerifier;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Testcontainers
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class KycWebhookIntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final String WEBHOOK_SECRET = "test-webhook-secret";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = TestDatabase.postgres();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("didit.webhook.secret", () -> WEBHOOK_SECRET);
        registry.add("didit.api.key", () -> "test-key");
        registry.add("didit.workflow.id", () -> "c86a81e4-5230-4b86-9f1a-d2a5d06dc4c0");
        registry.add("didit.api.base-url", () -> "http://localhost:9");
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DiditWebhookSignatureVerifier verifier;

    @MockitoBean
    private DiditApiClient diditApiClient;

    @BeforeEach
    void cleanKycTables() {
        jdbc.update("DELETE FROM kyc_webhook_events", new MapSqlParameterSource());
        jdbc.update("DELETE FROM kyc_audit_logs", new MapSqlParameterSource());
        jdbc.update("DELETE FROM kyc_sessions", new MapSqlParameterSource());
    }

    @Test
    void rejectsInvalidSignature() {
        String body = webhookBody("evt-invalid", "didit-sess-1", "Approved");
        HttpHeaders headers = signedHeaders(body);
        headers.set("X-Signature-V2", "deadbeef");

        ResponseEntity<Map> response = post(body, headers);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void rejectsStaleTimestamp() {
        String body = webhookBody("evt-stale", "didit-sess-1", "Approved");
        HttpHeaders headers = signedHeaders(body);
        headers.set("X-Timestamp", String.valueOf(Instant.now().getEpochSecond() - 3600));

        ResponseEntity<Map> response = post(body, headers);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void duplicateEventIdIsIgnored() {
        long userId = insertUser("kycdup");
        long customerId = insertCustomer(userId, "Kyc", "Dup");
        insertSession(customerId, userId, "didit-sess-dup", "IN_PROGRESS");

        when(diditApiClient.retrieveDecision(anyString())).thenReturn(
                new DiditApiClient.DiditDecisionResult("didit-sess-dup", "Approved", "Approved", null,
                        "{\"session_id\":\"didit-sess-dup\",\"status\":\"Approved\"}"));

        String body = webhookBody("evt-dup-1", "didit-sess-dup", "Approved");
        HttpHeaders headers = signedHeaders(body);

        ResponseEntity<Map> first = post(body, headers);
        ResponseEntity<Map> second = post(body, headers);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM kyc_webhook_events WHERE event_id = :id",
                new MapSqlParameterSource("id", "evt-dup-1"), Integer.class);
        assertThat(count).isEqualTo(1);

        String status = jdbc.queryForObject(
                "SELECT status FROM kyc_sessions WHERE didit_session_id = :sid",
                new MapSqlParameterSource("sid", "didit-sess-dup"), String.class);
        assertThat(status).isEqualTo("APPROVED");
    }

    @Test
    void kycEndpointsRequireAuthentication() {
        ResponseEntity<Map> response = rest.getForEntity("/api/kyc/me", Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private ResponseEntity<Map> post(String body, HttpHeaders headers) {
        return rest.exchange("/api/webhooks/didit", HttpMethod.POST,
                new HttpEntity<>(body, headers), Map.class);
    }

    private String webhookBody(String eventId, String sessionId, String status) {
        return "{\"event_id\":\"" + eventId + "\","
                + "\"webhook_type\":\"status.updated\","
                + "\"session_id\":\"" + sessionId + "\","
                + "\"status\":\"" + status + "\","
                + "\"timestamp\":" + Instant.now().getEpochSecond() + "}";
    }

    private HttpHeaders signedHeaders(String rawBody) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("X-Timestamp", String.valueOf(Instant.now().getEpochSecond()));
        headers.add("X-Signature-V2", hmac(WEBHOOK_SECRET, verifier.canonicalize(rawBody)));
        return headers;
    }

    private static String hmac(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private long insertUser(String prefix) {
        String name = prefix + "_" + SEQ.incrementAndGet();
        return jdbc.queryForObject("""
                INSERT INTO users (username, email, password_hash, role, status)
                VALUES (:u, :e, 'hash', 'CUSTOMER', 'ACTIVE')
                RETURNING id
                """, new MapSqlParameterSource()
                .addValue("u", name)
                .addValue("e", name + "@example.com"), Long.class);
    }

    private long insertCustomer(long userId, String first, String last) {
        String suffix = String.valueOf(SEQ.incrementAndGet());
        return jdbc.queryForObject("""
                INSERT INTO customers (user_id, first_name, last_name)
                VALUES (:uid, :f, :l)
                RETURNING id
                """, new MapSqlParameterSource()
                .addValue("uid", userId)
                .addValue("f", first + suffix)
                .addValue("l", last), Long.class);
    }

    private void insertSession(long customerId, long userId, String diditSessionId, String status) {
        jdbc.update("""
                INSERT INTO kyc_sessions (customer_id, user_id, workflow_id, vendor_data, didit_session_id, status)
                VALUES (:cid, :uid, 'wf', :vd, :dsid, :status)
                """, new MapSqlParameterSource()
                .addValue("cid", customerId)
                .addValue("uid", userId)
                .addValue("vd", "kbank:cust:" + customerId)
                .addValue("dsid", diditSessionId)
                .addValue("status", status));
    }
}
