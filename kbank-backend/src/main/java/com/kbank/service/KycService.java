package com.kbank.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbank.config.DiditProperties;
import com.kbank.dto.KycSessionResponse;
import com.kbank.exception.DuplicateResourceException;
import com.kbank.exception.KycProviderException;
import com.kbank.exception.ResourceNotFoundException;
import com.kbank.exception.WebhookSignatureException;
import com.kbank.model.Customer;
import com.kbank.model.KycSession;
import com.kbank.model.KycStatus;
import com.kbank.repository.CustomerRepository;
import com.kbank.repository.KycAuditLogRepository;
import com.kbank.repository.KycSessionRepository;
import com.kbank.repository.KycWebhookEventRepository;
import com.kbank.security.SecurityUserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class KycService {

    private static final Logger LOG = LoggerFactory.getLogger(KycService.class);

    private final DiditProperties properties;
    private final DiditApiClient diditApiClient;
    private final DiditWebhookSignatureVerifier signatureVerifier;
    private final KycSessionRepository kycSessionRepository;
    private final KycWebhookEventRepository webhookEventRepository;
    private final KycAuditLogRepository auditLogRepository;
    private final CustomerRepository customerRepository;
    private final ObjectMapper objectMapper;

    public KycService(DiditProperties properties,
                      DiditApiClient diditApiClient,
                      DiditWebhookSignatureVerifier signatureVerifier,
                      KycSessionRepository kycSessionRepository,
                      KycWebhookEventRepository webhookEventRepository,
                      KycAuditLogRepository auditLogRepository,
                      CustomerRepository customerRepository,
                      ObjectMapper objectMapper) {
        this.properties = properties;
        this.diditApiClient = diditApiClient;
        this.signatureVerifier = signatureVerifier;
        this.kycSessionRepository = kycSessionRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.auditLogRepository = auditLogRepository;
        this.customerRepository = customerRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public KycSessionResponse getMyKyc(SecurityUserDetails principal) {
        Customer customer = requireCustomer(principal);
        Optional<KycSession> existing = kycSessionRepository.findByCustomerId(customer.getId());
        if (existing.isPresent()) {
            return KycSessionResponse.from(existing.get());
        }
        KycSession none = new KycSession();
        none.setCustomerId(customer.getId());
        none.setUserId(principal.getId());
        none.setWorkflowId(properties.getWorkflowId());
        none.setStatus(KycStatus.NOT_STARTED);
        return KycSessionResponse.from(none);
    }

    @Transactional
    public KycSessionResponse startMyKyc(SecurityUserDetails principal) {
        Customer customer = requireCustomer(principal);
        Optional<KycSession> existingOpt = kycSessionRepository.findByCustomerId(customer.getId());

        KycSession session;
        if (existingOpt.isPresent()) {
            session = existingOpt.get();
            if (!canStartOrResume(session)) {
                audit(customer.getId(), principal.getId(), session.getId(), "KYC_START_BLOCKED", "CUSTOMER",
                        String.valueOf(principal.getId()), "DENIED", "KYC session already approved", null);
                throw new DuplicateResourceException("KYC verification is already approved for this account.");
            }
            // Resume an in-progress/review session instead of creating a duplicate.
            if (hasResumableSession(session)) {
                audit(customer.getId(), principal.getId(), session.getId(), "KYC_SESSION_RESUMED", "CUSTOMER",
                        String.valueOf(principal.getId()), "SUCCESS", "Returned existing Didit session URL", null);
                return KycSessionResponse.from(session);
            }
            resetForNewSession(session, customer.getId(), principal.getId());
        } else {
            session = new KycSession();
            session.setCustomerId(customer.getId());
            session.setUserId(principal.getId());
            session.setWorkflowId(properties.getWorkflowId());
            session.setVendorData(buildVendorData(customer.getId()));
            session.setStatus(KycStatus.NOT_STARTED);
            session.setMetadata(metadata(customer.getId(), principal.getId()));
            session = kycSessionRepository.save(session);
        }

        DiditApiClient.DiditSessionResult created;
        try {
            created = diditApiClient.createSession(session.getVendorData(), blankToNull(properties.getCallbackUrl()));
        } catch (KycProviderException e) {
            audit(customer.getId(), principal.getId(), session.getId(), "KYC_SESSION_CREATE_FAILED", "CUSTOMER",
                    String.valueOf(principal.getId()), "FAILED", "Didit session creation failed", null);
            throw e;
        }

        session.setDiditSessionId(created.sessionId());
        // session_token is short-lived/sensitive; do not persist or log it.
        session.setDiditSessionToken(null);
        session.setSessionNumber(created.sessionNumber());
        session.setVerificationUrl(created.url());
        session.setStatus(mapDiditStatus(created.status(), KycStatus.NOT_STARTED));
        kycSessionRepository.updateAfterCreate(session);

        audit(customer.getId(), principal.getId(), session.getId(), "KYC_SESSION_CREATED", "CUSTOMER",
                String.valueOf(principal.getId()), "SUCCESS", "Didit session created",
                "{\"diditSessionId\":\"" + mask(created.sessionId()) + "\"}");

        LOG.info("KYC session created for customerId={} diditSessionId={}", customer.getId(), mask(created.sessionId()));
        return KycSessionResponse.from(session);
    }

    @Transactional
    public void handleWebhook(String rawBody, String timestampHeader, String signatureV2, String signatureV1) {
        handleWebhook(rawBody, timestampHeader, signatureV2, signatureV1, null, null);
    }

    @Transactional
    public void handleWebhook(String rawBody,
                              String timestampHeader,
                              String signatureV2,
                              String signatureV1,
                              String signatureV2Previous,
                              String signatureV1Previous) {
        // Verify before parsing or trusting any payload field.
        signatureVerifier.verify(rawBody, timestampHeader, signatureV2, signatureV1, signatureV2Previous, signatureV1Previous);

        WebhookPayload payload = parseWebhookPayload(rawBody);
        if (payload.eventId == null || payload.eventId.isBlank()) {
            throw new WebhookSignatureException("Webhook payload missing event_id.");
        }

        String payloadHash = sha256(rawBody);
        boolean first = webhookEventRepository.tryRegister(
                payload.eventId, payload.eventType, payload.sessionId, true, payloadHash, "RECEIVED", null);
        if (!first) {
            // Allow retry only when the previous attempt failed (e.g. decision retrieval outage).
            if (!webhookEventRepository.reclaimFailed(payload.eventId)) {
                LOG.info("Duplicate Didit webhook ignored eventId={}", payload.eventId);
                return;
            }
            LOG.info("Retrying previously failed Didit webhook eventId={}", payload.eventId);
        }

        try {
            if (!isStatusUpdate(payload.eventType)) {
                webhookEventRepository.markProcessed(payload.eventId, "IGNORED", "Unsupported webhook type");
                return;
            }
            if (payload.sessionId == null || payload.sessionId.isBlank()) {
                webhookEventRepository.markProcessed(payload.eventId, "IGNORED", "Missing session_id");
                LOG.warn("Didit webhook missing session_id for eventId={}", payload.eventId);
                return;
            }

            Optional<KycSession> sessionOpt = kycSessionRepository.findByDiditSessionId(payload.sessionId);
            if (sessionOpt.isEmpty()) {
                webhookEventRepository.markProcessed(payload.eventId, "IGNORED", "Unknown session");
                audit(null, null, null, "KYC_WEBHOOK_UNKNOWN_SESSION", "DIDIT_WEBHOOK", "didit", "IGNORED",
                        "Webhook for unknown Didit session", "{\"eventId\":\"" + safe(payload.eventId) + "\"}");
                LOG.warn("Didit webhook for unknown session eventId={}", payload.eventId);
                return;
            }

            KycSession session = sessionOpt.get();

            // Webhook is a trigger only; final decision comes from the authoritative Didit API.
            DiditApiClient.DiditDecisionResult decision = diditApiClient.retrieveDecision(payload.sessionId);
            KycStatus newStatus = mapDiditStatus(
                    firstNonBlank(decision.status(), decision.decision(), payload.status), session.getStatus());

            if (session.getStatus() == KycStatus.APPROVED && newStatus != KycStatus.APPROVED) {
                webhookEventRepository.markProcessed(payload.eventId, "IGNORED", "Non-approved update after approval");
                audit(session.getCustomerId(), session.getUserId(), session.getId(), "KYC_WEBHOOK_IGNORED_REGRESSION",
                        "DIDIT_WEBHOOK", "didit", "IGNORED", "Ignored non-approved update after approval", null);
                return;
            }

            session.setStatus(newStatus);
            session.setDecision(blankToNull(decision.decision()));
            session.setDecisionReason(blankToNull(decision.reason()));
            session.setLastEventId(payload.eventId);
            session.setLastEventType(payload.eventType);
            session.setLastEventAt(payload.timestamp == null
                    ? OffsetDateTime.now(ZoneOffset.UTC)
                    : Instant.ofEpochSecond(payload.timestamp).atOffset(ZoneOffset.UTC));
            session.setLastWebhookReceivedAt(OffsetDateTime.now(ZoneOffset.UTC));
            session.setDecisionPayload(decision.sanitizedPayloadJson());
            kycSessionRepository.updateStatusFromWebhook(session);

            webhookEventRepository.markProcessed(payload.eventId, "PROCESSED", null);
            audit(session.getCustomerId(), session.getUserId(), session.getId(), "KYC_STATUS_UPDATED", "DIDIT_WEBHOOK",
                    "didit", "SUCCESS", "KYC status updated from verified webhook",
                    "{\"status\":\"" + newStatus.name() + "\"}");

            LOG.info("KYC status updated customerId={} status={}", session.getCustomerId(), newStatus);
        } catch (KycProviderException e) {
            // Throw to return 502 so Didit can retry. Transaction rollback discards the event claim.
            throw e;
        }
    }

    private boolean canStartOrResume(KycSession session) {
        return session.getStatus() == null || session.getStatus().canStartNewSession()
                || session.getStatus() == KycStatus.IN_PROGRESS || session.getStatus() == KycStatus.IN_REVIEW;
    }

    private boolean hasResumableSession(KycSession session) {
        return session.getDiditSessionId() != null && !session.getDiditSessionId().isBlank()
                && session.getVerificationUrl() != null && !session.getVerificationUrl().isBlank()
                && (session.getStatus() == KycStatus.NOT_STARTED
                    || session.getStatus() == KycStatus.IN_PROGRESS
                    || session.getStatus() == KycStatus.IN_REVIEW);
    }

    private void resetForNewSession(KycSession session, Long customerId, Long userId) {
        session.setWorkflowId(properties.getWorkflowId());
        session.setVendorData(buildVendorData(customerId));
        session.setStatus(KycStatus.NOT_STARTED);
        session.setDecision(null);
        session.setDecisionReason(null);
        session.setDiditSessionId(null);
        session.setDiditSessionToken(null);
        session.setSessionNumber(null);
        session.setVerificationUrl(null);
        session.setLastEventId(null);
        session.setLastEventType(null);
        session.setLastEventAt(null);
        session.setLastWebhookReceivedAt(null);
        session.setDecisionPayload(null);
        session.setMetadata(metadata(customerId, userId));
        // Clear prior Didit/session state before creating a new attempt on the same customer row.
        kycSessionRepository.resetForRestart(session);
    }

    private Customer requireCustomer(SecurityUserDetails principal) {
        if (principal == null) {
            throw new ResourceNotFoundException("Authentication required");
        }
        return customerRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
    }

    static String buildVendorData(Long customerId) {
        // Stable internal reference; no email/PII.
        return "kbank:cust:" + customerId;
    }

    static KycStatus mapDiditStatus(String status, KycStatus fallback) {
        if (status == null || status.isBlank()) {
            return fallback == null ? KycStatus.NOT_STARTED : fallback;
        }
        try {
            return KycStatus.fromDiditStatus(status);
        } catch (IllegalArgumentException e) {
            return fallback == null ? KycStatus.IN_PROGRESS : fallback;
        }
    }

    private String metadata(Long customerId, Long userId) {
        try {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("customerId", customerId);
            m.put("userId", userId);
            m.put("source", "kbank");
            return objectMapper.writeValueAsString(m);
        } catch (Exception e) {
            return "{}";
        }
    }

    private void audit(Long customerId, Long userId, Long kycSessionId, String action, String actorType,
                       String actorId, String outcome, String message, String detailsJson) {
        try {
            auditLogRepository.log(customerId, userId, kycSessionId, action, actorType, actorId, outcome, message, detailsJson);
        } catch (Exception e) {
            LOG.warn("Failed to write KYC audit log action={} outcome={}", action, outcome);
        }
    }

    private WebhookPayload parseWebhookPayload(String rawBody) {
        try {
            JsonNode node = objectMapper.readTree(rawBody);
            WebhookPayload p = new WebhookPayload();
            p.eventId = text(node, "event_id");
            p.eventType = firstNonBlank(text(node, "webhook_type"), text(node, "event_type"));
            p.sessionId = text(node, "session_id");
            p.status = text(node, "status");
            p.timestamp = node.has("timestamp") && node.get("timestamp").canConvertToLong()
                    ? node.get("timestamp").asLong() : null;
            if (p.sessionId == null && node.has("data")) {
                p.sessionId = text(node.get("data"), "session_id");
                if (p.status == null) p.status = text(node.get("data"), "status");
            }
            return p;
        } catch (Exception e) {
            throw new WebhookSignatureException("Invalid webhook payload.");
        }
    }

    private static boolean isStatusUpdate(String eventType) {
        return eventType != null && eventType.toLowerCase().contains("status");
    }

    private static String text(JsonNode node, String field) {
        if (node == null) return null;
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode()) return null;
        String s = value.asText();
        return s == null || s.isBlank() ? null : s;
    }

    private static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return "unavailable";
        }
    }

    private static String mask(String value) {
        if (value == null || value.isBlank()) return "(empty)";
        String t = value.trim();
        return t.length() <= 8 ? "***" : t.substring(0, 4) + "..." + t.substring(t.length() - 4);
    }

    private static String safe(String value) {
        return value == null ? "" : value.replaceAll("[^A-Za-z0-9._:-]", "");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String v : values) if (v != null && !v.isBlank()) return v;
        return null;
    }

    private static final class WebhookPayload {
        String eventId;
        String eventType;
        String sessionId;
        String status;
        Long timestamp;
    }
}
