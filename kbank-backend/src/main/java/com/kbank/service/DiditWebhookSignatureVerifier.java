package com.kbank.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.kbank.config.DiditProperties;
import com.kbank.exception.WebhookSignatureException;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

/**
 * Verifies Didit webhooks before any payload is trusted.
 *
 * - X-Timestamp must be a unix-seconds value within the configured skew window.
 * - X-Signature-V2 is HMAC-SHA256(secret, canonical JSON with sorted keys) hex.
 * - X-Signature (v1) is accepted as HMAC-SHA256(secret, raw body) hex for compatibility.
 */
@Service
public class DiditWebhookSignatureVerifier {

    private final DiditProperties properties;
    private final ObjectMapper objectMapper;
    private final ObjectMapper canonicalMapper;

    public DiditWebhookSignatureVerifier(DiditProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.canonicalMapper = objectMapper.copy();
        this.canonicalMapper.getFactory().configure(com.fasterxml.jackson.core.JsonGenerator.Feature.ESCAPE_NON_ASCII, false);
    }

    public void verify(String rawBody, String timestampHeader, String signatureV2, String signatureV1) {
        verify(rawBody, timestampHeader, signatureV2, signatureV1, null, null);
    }

    public void verify(String rawBody,
                       String timestampHeader,
                       String signatureV2,
                       String signatureV1,
                       String signatureV2Previous,
                       String signatureV1Previous) {
        if (!properties.isWebhookConfigured()) {
            throw new WebhookSignatureException("Webhook secret is not configured.");
        }
        if (rawBody == null) {
            throw new WebhookSignatureException("Invalid webhook payload.");
        }
        validateTimestamp(timestampHeader);

        String canonical = null;
        boolean v2Valid = false;
        if (hasText(signatureV2)) {
            canonical = canonicalize(rawBody);
            v2Valid = matchesAnySecret(signatureV2, canonical, signatureV2Previous);
        }

        // Accept legacy raw-body signature only when V2 is absent to avoid downgrade attacks.
        boolean v1Valid = !hasText(signatureV2)
                && hasText(signatureV1)
                && matchesAnySecret(signatureV1, rawBody, signatureV1Previous);

        if (!v2Valid && !v1Valid) {
            throw new WebhookSignatureException("Invalid webhook signature.");
        }
    }

    private boolean matchesAnySecret(String signature, String payload, String previousSignature) {
        String currentSecret = properties.getWebhookSecret();
        if (constantTimeEquals(signature, hmac(currentSecret, payload))) {
            return true;
        }
        String previousSecret = properties.getWebhookSecretPrevious();
        if (hasText(previousSecret)) {
            // Rotation window: Didit may send -Previous headers signed with the replaced secret.
            if (hasText(previousSignature) && constantTimeEquals(previousSignature, hmac(previousSecret, payload))) {
                return true;
            }
            // Also accept current header against previous secret for defensive compatibility.
            if (constantTimeEquals(signature, hmac(previousSecret, payload))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public void validateTimestamp(String timestampHeader) {
        if (timestampHeader == null || timestampHeader.isBlank()) {
            throw new WebhookSignatureException("Missing webhook timestamp.");
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException e) {
            throw new WebhookSignatureException("Invalid webhook timestamp.");
        }
        long now = Instant.now().getEpochSecond();
        long skew = properties.getWebhookMaxSkewSeconds();
        if (Math.abs(now - timestamp) > skew) {
            throw new WebhookSignatureException("Stale webhook timestamp.");
        }
    }

    public String canonicalize(String rawBody) {
        try {
            JsonNode node = objectMapper.readTree(rawBody);
            Object sorted = toSorted(node);
            // Re-serialize with sorted keys and Unicode preserved (Didit X-Signature-V2 canonical form).
            return canonicalMapper.writeValueAsString(sorted);
        } catch (WebhookSignatureException e) {
            throw e;
        } catch (Exception e) {
            throw new WebhookSignatureException("Invalid webhook payload.");
        }
    }

    private Object toSorted(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isObject()) {
            TreeMap<String, Object> result = new TreeMap<>();
            node.fields().forEachRemaining(entry -> result.put(entry.getKey(), toSorted(entry.getValue())));
            return result;
        }
        if (node.isArray()) {
            java.util.List<Object> list = new java.util.ArrayList<>();
            for (JsonNode child : node) {
                list.add(toSorted(child));
            }
            return list;
        }
        if (node.isNumber()) {
            return node.numberValue();
        }
        if (node.isBoolean()) {
            return node.booleanValue();
        }
        return node.asText();
    }

    private static String hmac(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new WebhookSignatureException("Could not verify webhook signature.");
        }
    }

    private static boolean constantTimeEquals(String actual, String expected) {
        try {
            byte[] a = actual.getBytes(StandardCharsets.UTF_8);
            byte[] b = expected.getBytes(StandardCharsets.UTF_8);
            return a.length == b.length && MessageDigest.isEqual(a, b);
        } catch (Exception e) {
            return false;
        }
    }
}
