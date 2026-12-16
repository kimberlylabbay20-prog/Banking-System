package com.kbank.repository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

@Repository
public class KycWebhookEventRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public KycWebhookEventRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Atomically registers an event id. Returns true only for the first occurrence.
     * Uses the unique constraint on kyc_webhook_events.event_id for correctness under concurrency.
     */
    public boolean tryRegister(String eventId,
                               String eventType,
                               String diditSessionId,
                               boolean signatureValid,
                               String payloadHash,
                               String processingResult,
                               String errorMessage) {
        String sql = """
                INSERT INTO kyc_webhook_events
                    (event_id, event_type, didit_session_id, signature_valid, payload_hash,
                     processing_result, received_at, processed_at, error_message)
                VALUES
                    (:eventId, :eventType, :diditSessionId, :signatureValid, :payloadHash,
                     :processingResult, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, :errorMessage)
                ON CONFLICT (event_id) DO NOTHING
                """;
        try {
            return jdbc.update(sql, new MapSqlParameterSource()
                    .addValue("eventId", eventId)
                    .addValue("eventType", eventType)
                    .addValue("diditSessionId", diditSessionId)
                    .addValue("signatureValid", signatureValid)
                    .addValue("payloadHash", payloadHash)
                    .addValue("processingResult", processingResult)
                    .addValue("errorMessage", errorMessage)) == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    /**
     * Allows a previously FAILED event to be retried (e.g. transient decision retrieval failure).
     * Returns true only when this caller claimed the retry.
     */
    public boolean reclaimFailed(String eventId) {
        return jdbc.update("""
                UPDATE kyc_webhook_events
                SET processing_result = 'RECEIVED',
                    error_message = NULL,
                    processed_at = CURRENT_TIMESTAMP
                WHERE event_id = :eventId
                  AND processing_result = 'FAILED'
                """, new MapSqlParameterSource("eventId", eventId)) == 1;
    }

    public Optional<KycWebhookEventRecord> findByEventId(String eventId) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT id, event_id, event_type, didit_session_id, payload_hash, processing_result "
                            + "FROM kyc_webhook_events WHERE event_id = :eventId",
                    new MapSqlParameterSource("eventId", eventId),
                    (rs, row) -> new KycWebhookEventRecord(
                            rs.getLong("id"),
                            rs.getString("event_id"),
                            rs.getString("event_type"),
                            rs.getString("didit_session_id"),
                            rs.getString("payload_hash"),
                            rs.getString("processing_result"))));
        } catch (org.springframework.dao.EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public void markProcessed(String eventId, String result, String errorMessage) {
        jdbc.update("""
                UPDATE kyc_webhook_events
                SET processing_result = :result,
                    error_message = :errorMessage,
                    processed_at = :processedAt
                WHERE event_id = :eventId
                """, new MapSqlParameterSource()
                .addValue("eventId", eventId)
                .addValue("result", result)
                .addValue("errorMessage", errorMessage)
                .addValue("processedAt", OffsetDateTime.now()));
    }
}
