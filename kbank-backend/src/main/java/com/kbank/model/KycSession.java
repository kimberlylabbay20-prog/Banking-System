package com.kbank.model;

import java.time.OffsetDateTime;

public class KycSession {
    private Long id;
    private Long customerId;
    private Long userId;
    private String workflowId;
    private String vendorData;
    private String diditSessionId;
    private String diditSessionToken;
    private Long sessionNumber;
    private String verificationUrl;
    private KycStatus status;
    private String decision;
    private String decisionReason;
    private OffsetDateTime diditCreatedAt;
    private OffsetDateTime diditExpiresAt;
    private String lastEventId;
    private String lastEventType;
    private OffsetDateTime lastEventAt;
    private OffsetDateTime lastWebhookReceivedAt;
    private String decisionPayload;
    private String metadata;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getWorkflowId() { return workflowId; }
    public void setWorkflowId(String workflowId) { this.workflowId = workflowId; }
    public String getVendorData() { return vendorData; }
    public void setVendorData(String vendorData) { this.vendorData = vendorData; }
    public String getDiditSessionId() { return diditSessionId; }
    public void setDiditSessionId(String diditSessionId) { this.diditSessionId = diditSessionId; }
    public String getDiditSessionToken() { return diditSessionToken; }
    public void setDiditSessionToken(String diditSessionToken) { this.diditSessionToken = diditSessionToken; }
    public Long getSessionNumber() { return sessionNumber; }
    public void setSessionNumber(Long sessionNumber) { this.sessionNumber = sessionNumber; }
    public String getVerificationUrl() { return verificationUrl; }
    public void setVerificationUrl(String verificationUrl) { this.verificationUrl = verificationUrl; }
    public KycStatus getStatus() { return status; }
    public void setStatus(KycStatus status) { this.status = status; }
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public OffsetDateTime getDiditCreatedAt() { return diditCreatedAt; }
    public void setDiditCreatedAt(OffsetDateTime diditCreatedAt) { this.diditCreatedAt = diditCreatedAt; }
    public OffsetDateTime getDiditExpiresAt() { return diditExpiresAt; }
    public void setDiditExpiresAt(OffsetDateTime diditExpiresAt) { this.diditExpiresAt = diditExpiresAt; }
    public String getLastEventId() { return lastEventId; }
    public void setLastEventId(String lastEventId) { this.lastEventId = lastEventId; }
    public String getLastEventType() { return lastEventType; }
    public void setLastEventType(String lastEventType) { this.lastEventType = lastEventType; }
    public OffsetDateTime getLastEventAt() { return lastEventAt; }
    public void setLastEventAt(OffsetDateTime lastEventAt) { this.lastEventAt = lastEventAt; }
    public OffsetDateTime getLastWebhookReceivedAt() { return lastWebhookReceivedAt; }
    public void setLastWebhookReceivedAt(OffsetDateTime lastWebhookReceivedAt) { this.lastWebhookReceivedAt = lastWebhookReceivedAt; }
    public String getDecisionPayload() { return decisionPayload; }
    public void setDecisionPayload(String decisionPayload) { this.decisionPayload = decisionPayload; }
    public String getMetadata() { return metadata; }
    public void setMetadata(String metadata) { this.metadata = metadata; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
