package com.kbank;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbank.config.DiditProperties;
import com.kbank.exception.WebhookSignatureException;
import com.kbank.service.DiditWebhookSignatureVerifier;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiditWebhookSignatureVerifierTest {

    private final DiditProperties props = new DiditProperties(
            "https://verification.didit.me", "key", "wf", "secret123", "", "", "sandbox", 300);
    private final DiditWebhookSignatureVerifier verifier =
            new DiditWebhookSignatureVerifier(props, new ObjectMapper());

    @Test
    void verifiesValidV2Signature() {
        String raw = "{\"z\":1,\"a\":2}";
        String sig = hmac("secret123", verifier.canonicalize(raw));
        String ts = String.valueOf(Instant.now().getEpochSecond());

        assertThatCode(() -> verifier.verify(raw, ts, sig, null)).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidSignature() {
        String raw = "{\"event_id\":\"e1\"}";
        String ts = String.valueOf(Instant.now().getEpochSecond());

        assertThatThrownBy(() -> verifier.verify(raw, ts, "deadbeef", null))
                .isInstanceOf(WebhookSignatureException.class)
                .hasMessageContaining("Invalid webhook signature");
    }

    @Test
    void rejectsStaleTimestamp() {
        String raw = "{\"event_id\":\"e1\"}";
        String sig = hmac("secret123", verifier.canonicalize(raw));
        String oldTs = String.valueOf(Instant.now().getEpochSecond() - 3600);

        assertThatThrownBy(() -> verifier.verify(raw, oldTs, sig, null))
                .isInstanceOf(WebhookSignatureException.class)
                .hasMessageContaining("timestamp");
    }

    @Test
    void rejectsMissingSecret() {
        DiditProperties unconfigured = new DiditProperties(
                "https://verification.didit.me", "key", "wf", "", "", "", "sandbox", 300);
        DiditWebhookSignatureVerifier v = new DiditWebhookSignatureVerifier(unconfigured, new ObjectMapper());
        String raw = "{\"event_id\":\"e1\"}";
        String ts = String.valueOf(Instant.now().getEpochSecond());

        assertThatThrownBy(() -> v.verify(raw, ts, "anything", null))
                .isInstanceOf(WebhookSignatureException.class)
                .hasMessageContaining("not configured");
    }

    @Test
    void canonicalizationIsKeyOrderIndependent() {
        assertThat(verifier.canonicalize("{\"b\":2,\"a\":1}"))
                .isEqualTo(verifier.canonicalize("{\"a\":1,\"b\":2}"));
    }

    @Test
    void canonicalizationHandlesNestedObjectsUnicodeAndNumbers() {
        String raw = "{\"z\":{\"b\":2,\"a\":1},\"name\":\"JosÃ©\",\"n\":1.5,\"arr\":[{\"y\":2,\"x\":1},null,true]}";
        assertThat(verifier.canonicalize(raw))
                .isEqualTo("{\"arr\":[{\"x\":1,\"y\":2},null,true],\"n\":1.5,\"name\":\"JosÃ©\",\"z\":{\"a\":1,\"b\":2}}");
    }

    @Test
    void rejectsMissingTimestamp() {
        String raw = "{\"event_id\":\"e1\"}";
        String sig = hmac("secret123", verifier.canonicalize(raw));
        assertThatThrownBy(() -> verifier.verify(raw, null, sig, null))
                .isInstanceOf(WebhookSignatureException.class)
                .hasMessageContaining("Missing webhook timestamp");
    }

    @Test
    void rejectsInvalidTimestamp() {
        String raw = "{\"event_id\":\"e1\"}";
        String sig = hmac("secret123", verifier.canonicalize(raw));
        assertThatThrownBy(() -> verifier.verify(raw, "not-a-number", sig, null))
                .isInstanceOf(WebhookSignatureException.class)
                .hasMessageContaining("Invalid webhook timestamp");
    }

    @Test
    void acceptsPreviousSecretDuringRotation() {
        DiditProperties rotating = new DiditProperties(
                "https://verification.didit.me", "key", "wf", "new-secret", "old-secret", "", "sandbox", 300);
        DiditWebhookSignatureVerifier v = new DiditWebhookSignatureVerifier(rotating, new ObjectMapper());
        String raw = "{\"b\":2,\"a\":{\"d\":4,\"c\":3},\"s\":\"line\\nbreak\"}";
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String oldSig = hmac("old-secret", v.canonicalize(raw));

        assertThatCode(() -> v.verify(raw, ts, oldSig, null, null, null)).doesNotThrowAnyException();
    }

    @Test
    void rejectsWhenOnlyPreviousHeaderMatchesButNoPreviousSecretConfigured() {
        String raw = "{\"event_id\":\"e1\"}";
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String sig = hmac("wrong", verifier.canonicalize(raw));
        assertThatThrownBy(() -> verifier.verify(raw, ts, sig, null, "also-wrong", null))
                .isInstanceOf(WebhookSignatureException.class)
                .hasMessageContaining("Invalid webhook signature");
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
}
