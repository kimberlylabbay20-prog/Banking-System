package com.kbank.ui.model;

import java.time.OffsetDateTime;

/**
 * Customer-visible KYC session view. The backend is the only authority for
 * status and for the hosted verification URL; no Didit secrets reach the UI.
 */
public class KycSession {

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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getWorkflowId() { return workflowId; }
    public void setWorkflowId(String workflowId) { this.workflowId = workflowId; }
    public String getDiditSessionId() { return diditSessionId; }
    public void setDiditSessionId(String diditSessionId) { this.diditSessionId = diditSessionId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public String getVerificationUrl() { return verificationUrl; }
    public void setVerificationUrl(String verificationUrl) { this.verificationUrl = verificationUrl; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public OffsetDateTime getLastWebhookReceivedAt() { return lastWebhookReceivedAt; }
    public void setLastWebhookReceivedAt(OffsetDateTime lastWebhookReceivedAt) { this.lastWebhookReceivedAt = lastWebhookReceivedAt; }
    public boolean isCanStart() { return canStart; }
    public void setCanStart(boolean canStart) { this.canStart = canStart; }
}
