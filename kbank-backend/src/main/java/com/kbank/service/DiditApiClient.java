package com.kbank.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kbank.config.DiditProperties;
import com.kbank.exception.KycConfigurationException;
import com.kbank.exception.KycProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server-side Didit API client. API key is only used here and is never returned to clients/UI.
 */
@Service
public class DiditApiClient {

    private static final Logger LOG = LoggerFactory.getLogger(DiditApiClient.class);

    private final DiditProperties properties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public DiditApiClient(DiditProperties properties, RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.properties = properties;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    public DiditSessionResult createSession(String vendorData, String callbackUrl) {
        requireConfigured();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("workflow_id", properties.getWorkflowId());
        body.put("vendor_data", vendorData);
        if (callbackUrl != null && !callbackUrl.isBlank()) {
            body.put("callback", callbackUrl);
            body.put("callback_method", "POST");
        }
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "kbank");
        metadata.put("environment", properties.getEnvironment());
        body.put("metadata", metadata);

        try {
            String requestJson = objectMapper.writeValueAsString(body);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
            headers.set("x-api-key", properties.getApiKey());

            ResponseEntity<String> response = restTemplate.exchange(
                    properties.getApiBaseUrl() + "/v3/session/",
                    HttpMethod.POST,
                    new HttpEntity<>(requestJson, headers),
                    String.class);

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new KycProviderException("Didit did not create a verification session. Please try again.");
            }

            JsonNode node = objectMapper.readTree(response.getBody());
            String sessionId = text(node, "session_id");
            String token = text(node, "session_token");
            String url = text(node, "url");
            if (sessionId == null || url == null) {
                throw new KycProviderException("Didit returned an incomplete verification session. Please try again.");
            }
            Long sessionNumber = longValue(node, "session_number");
            String status = firstNonBlank(text(node, "status"), "NOT_STARTED");

            return new DiditSessionResult(sessionId, token, sessionNumber, url, status, sanitize(node).toString());
        } catch (KycProviderException | KycConfigurationException e) {
            throw e;
        } catch (RestClientException e) {
            LOG.warn("Didit session creation failed: {}", e.getClass().getSimpleName());
            throw new KycProviderException("Could not reach the verification service. Please try again.", e);
        } catch (Exception e) {
            throw new KycProviderException("Could not process the verification service response.", e);
        }
    }

    public DiditDecisionResult retrieveDecision(String diditSessionId) {
        requireConfigured();
        if (diditSessionId == null || diditSessionId.isBlank()) {
            throw new KycProviderException("Verification session reference is missing.");
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
            headers.set("x-api-key", properties.getApiKey());

            ResponseEntity<String> response = restTemplate.exchange(
                    properties.getApiBaseUrl() + "/v3/session/" + encodePath(diditSessionId) + "/decision/",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    String.class);

            if (response.getBody() == null) {
                throw new KycProviderException("Didit decision was unavailable.");
            }
            JsonNode node = objectMapper.readTree(response.getBody());
            return new DiditDecisionResult(
                    text(node, "session_id"),
                    text(node, "status"),
                    text(node, "decision"),
                    text(node, "reason"),
                    sanitize(node).toString());
        } catch (KycProviderException e) {
            throw e;
        } catch (RestClientException e) {
            LOG.warn("Didit decision retrieval failed: {}", e.getClass().getSimpleName());
            throw new KycProviderException("Could not retrieve the verification decision.", e);
        } catch (Exception e) {
            throw new KycProviderException("Could not process the verification decision response.", e);
        }
    }

    private void requireConfigured() {
        if (!properties.isConfiguredForSessionCreation()) {
            throw new KycConfigurationException("Verification service is not configured. Contact support.");
        }
    }

    /**
     * Removes identity document/biometric fields before persistence. Only decision metadata is retained.
     */
    private JsonNode sanitize(JsonNode node) {
        ObjectNode copy = node.deepCopy();
        String[] sensitive = {
                "document", "documents", "document_images", "selfie", "selfies", "biometric",
                "face", "face_image", "images", "image", "photo", "person", "identity",
                "extracted_data", "raw", "payload", "session_token", "api_key", "url"
        };
        for (String field : sensitive) {
            removeRecursive(copy, field);
        }
        return copy;
    }

    private void removeRecursive(JsonNode node, String field) {
        if (node instanceof ObjectNode obj) {
            obj.remove(field);
            for (JsonNode child : obj) {
                removeRecursive(child, field);
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                removeRecursive(child, field);
            }
        }
    }

    private static String text(JsonNode node, String field) {
        if (node == null) return null;
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode()) return null;
        String s = value.asText();
        return s == null || s.isBlank() ? null : s;
    }

    private static Long longValue(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        if (value == null || !value.canConvertToLong()) return null;
        return value.asLong();
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }

    private static String encodePath(String value) {
        return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public record DiditSessionResult(String sessionId,
                                     String sessionToken,
                                     Long sessionNumber,
                                     String url,
                                     String status,
                                     String sanitizedPayloadJson) {
    }

    public record DiditDecisionResult(String sessionId,
                                      String status,
                                      String decision,
                                      String reason,
                                      String sanitizedPayloadJson) {
    }
}
