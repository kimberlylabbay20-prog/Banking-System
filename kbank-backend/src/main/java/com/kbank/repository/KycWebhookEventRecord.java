package com.kbank.repository;

public record KycWebhookEventRecord(
        Long id,
        String eventId,
        String eventType,
        String sessionId,
        String payloadHash,
        String processingResult) {
}
