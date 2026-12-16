package com.kbank;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbank.config.DiditProperties;
import com.kbank.dto.KycSessionResponse;
import com.kbank.exception.DuplicateResourceException;
import com.kbank.exception.WebhookSignatureException;
import com.kbank.model.Customer;
import com.kbank.model.KycSession;
import com.kbank.model.KycStatus;
import com.kbank.model.Role;
import com.kbank.model.User;
import com.kbank.model.UserStatus;
import com.kbank.repository.CustomerRepository;
import com.kbank.repository.KycAuditLogRepository;
import com.kbank.repository.KycSessionRepository;
import com.kbank.repository.KycWebhookEventRepository;
import com.kbank.security.SecurityUserDetails;
import com.kbank.service.DiditApiClient;
import com.kbank.service.DiditWebhookSignatureVerifier;
import com.kbank.service.KycService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KycServiceUnitTest {

    private static final String SECRET = "test-webhook-secret";

    private DiditProperties properties;
    private DiditApiClient diditApiClient;
    private KycSessionRepository sessionRepository;
    private KycWebhookEventRepository eventRepository;
    private KycAuditLogRepository auditRepository;
    private CustomerRepository customerRepository;
    private DiditWebhookSignatureVerifier verifier;
    private KycService service;
    private ObjectMapper mapper;

    private SecurityUserDetails principal;

    @BeforeEach
    void setUp() {
        properties = new DiditProperties(
                "https://verification.didit.me", "test-key", "wf-123", SECRET, "", "", "sandbox", 300);
        mapper = new ObjectMapper();
        diditApiClient = mock(DiditApiClient.class);
        sessionRepository = mock(KycSessionRepository.class);
        eventRepository = mock(KycWebhookEventRepository.class);
        auditRepository = mock(KycAuditLogRepository.class);
        customerRepository = mock(CustomerRepository.class);
        verifier = new DiditWebhookSignatureVerifier(properties, mapper);
        service = new KycService(properties, diditApiClient, verifier, sessionRepository,
                eventRepository, auditRepository, customerRepository, mapper);

        User user = new User();
        user.setId(7L);
        user.setRole(Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        principal = new SecurityUserDetails(user);

        Customer customer = new Customer();
        customer.setId(11L);
        customer.setUserId(7L);
        when(customerRepository.findByUserId(7L)).thenReturn(Optional.of(customer));
    }

    @Test
    void startCreatesDiditSessionAndPersistsHostedUrl() {
        when(sessionRepository.findByCustomerId(11L)).thenReturn(Optional.empty());
        when(sessionRepository.save(any(KycSession.class))).thenAnswer(invocation -> {
            KycSession saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });
        when(diditApiClient.createSession(eq("kbank:cust:11"), isNull())).thenReturn(
                new DiditApiClient.DiditSessionResult(
                        "didit-123", "token-xyz", 55L, "https://verification.didit.me/verify/didit-123",
                        "Approved", "{\"session_id\":\"didit-123\"}"));

        KycSessionResponse response = service.startMyKyc(principal);

        assertThat(response.getStatus()).isEqualTo("APPROVED");
        assertThat(response.getVerificationUrl()).isEqualTo("https://verification.didit.me/verify/didit-123");
        assertThat(response.isCanStart()).isFalse();

        ArgumentCaptor<KycSession> captor = ArgumentCaptor.forClass(KycSession.class);
        verify(sessionRepository).save(captor.capture());
        assertThat(captor.getValue().getVendorData()).isEqualTo("kbank:cust:11");
        assertThat(captor.getValue().getUserId()).isEqualTo(7L);
        verify(sessionRepository).updateAfterCreate(any(KycSession.class));
        verify(auditRepository).log(eq(11L), eq(7L), eq(100L), eq("KYC_SESSION_CREATED"),
                eq("CUSTOMER"), anyString(), eq("SUCCESS"), anyString(), any());
    }

    @Test
    void startRejectsApprovedCustomer() {
        KycSession approved = session(100L, KycStatus.APPROVED, "didit-123");
        when(sessionRepository.findByCustomerId(11L)).thenReturn(Optional.of(approved));

        assertThatThrownBy(() -> service.startMyKyc(principal))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already approved");
        verifyNoInteractions(diditApiClient);
    }

    @Test
    void webhookWithInvalidSignatureIsRejectedBeforeTrustingPayload() {
        String body = "{\"event_id\":\"evt-1\",\"webhook_type\":\"status.updated\",\"session_id\":\"didit-1\"}";

        assertThatThrownBy(() -> service.handleWebhook(body, String.valueOf(Instant.now().getEpochSecond()), "bad", null))
                .isInstanceOf(WebhookSignatureException.class);
        verifyNoInteractions(diditApiClient, sessionRepository, eventRepository);
    }

    @Test
    void duplicateWebhookEventIsIgnored() {
        String body = "{\"event_id\":\"evt-dup\",\"webhook_type\":\"status.updated\",\"session_id\":\"didit-123\"}";
        when(eventRepository.tryRegister(anyString(), anyString(), anyString(), eq(true),
                anyString(), eq("RECEIVED"), isNull())).thenReturn(false);

        service.handleWebhook(body, timestamp(), signature(body), null);

        verify(eventRepository).tryRegister(eq("evt-dup"), eq("status.updated"), eq("didit-123"),
                eq(true), anyString(), eq("RECEIVED"), isNull());
        verifyNoInteractions(diditApiClient);
        verify(sessionRepository, never()).updateStatusFromWebhook(any());
    }

    @Test
    void webhookUsesAuthoritativeDecision() {
        KycSession inProgress = session(100L, KycStatus.IN_PROGRESS, "didit-123");
        when(sessionRepository.findByDiditSessionId("didit-123")).thenReturn(Optional.of(inProgress));
        when(eventRepository.tryRegister(anyString(), anyString(), anyString(), eq(true),
                anyString(), eq("RECEIVED"), isNull())).thenReturn(true);
        when(diditApiClient.retrieveDecision("didit-123")).thenReturn(
                new DiditApiClient.DiditDecisionResult(
                        "didit-123", "Approved", "Approved", null,
                        "{\"session_id\":\"didit-123\",\"status\":\"Approved\"}"));

        String body = "{\"event_id\":\"evt-1\",\"webhook_type\":\"status.updated\","
                + "\"session_id\":\"didit-123\",\"status\":\"In Review\"}";
        service.handleWebhook(body, timestamp(), signature(body), null);

        ArgumentCaptor<KycSession> captor = ArgumentCaptor.forClass(KycSession.class);
        verify(sessionRepository).updateStatusFromWebhook(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(KycStatus.APPROVED);
        verify(eventRepository).markProcessed("evt-1", "PROCESSED", null);
        verify(auditRepository).log(eq(11L), eq(7L), eq(100L), eq("KYC_STATUS_UPDATED"),
                eq("DIDIT_WEBHOOK"), eq("didit"), eq("SUCCESS"), anyString(), any());
    }

    private static KycSession session(Long id, KycStatus status, String diditSessionId) {
        KycSession session = new KycSession();
        session.setId(id);
        session.setCustomerId(11L);
        session.setUserId(7L);
        session.setStatus(status);
        session.setDiditSessionId(diditSessionId);
        session.setVendorData("kbank:cust:11");
        return session;
    }

    private String timestamp() {
        return String.valueOf(Instant.now().getEpochSecond());
    }

    private String signature(String rawBody) {
        return hmac(SECRET, verifier.canonicalize(rawBody));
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
