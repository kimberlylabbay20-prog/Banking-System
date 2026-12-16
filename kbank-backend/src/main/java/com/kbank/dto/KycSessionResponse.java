package com.kbank.dto;

import com.kbank.model.KycSession;
import com.kbank.model.KycStatus;

import java.time.OffsetDateTime;

public class KycSessionResponse {
    private Long id;
    private Long customerId;
    private String workflowId;
    private String diditSessionId;
    private String status;
    private String decision;
    private String decisionReason;
    private String verificationUrl;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private OffsetDateTime lastWebhookReceivedAt;
    private boolean canStart;

    public static KycSessionResponse from(KycSession session) {
        KycSessionResponse r = new KycSessionResponse();
        r.id = session.getId();
        r.customerId = session.getCustomerId();
        r.workflowId = session.getWorkflowId();
        r.diditSessionId = session.getDiditSessionId();
        r.status = session.getStatus() == null ? KycStatus.NOT_STARTED.name() : session.getStatus().name();
        r.decision = session.getDecision();
        r.decisionReason = session.getDecisionReason();
        r.verificationUrl = session.getVerificationUrl();
        r.createdAt = session.getCreatedAt();
        r.updatedAt = session.getUpdatedAt();
        r.lastWebhookReceivedAt = session.getLastWebhookReceivedAt();
        r.canStart = session.getStatus() == null || session.getStatus().canStartNewSession();
        return r;
    }

    public Long getId() { return id; }
    public Long getCustomerId() { return customerId; }
    public String getWorkflowId() { return workflowId; }
    public String getDiditSessionId() { return diditSessionId; }
    public String getStatus() { return status; }
    public String getDecision() { return decision; }
    public String getDecisionReason() { return decisionReason; }
    public String getVerificationUrl() { return verificationUrl; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public OffsetDateTime getLastWebhookReceivedAt() { return lastWebhookReceivedAt; }
    public boolean isCanStart() { return canStart; }
}
