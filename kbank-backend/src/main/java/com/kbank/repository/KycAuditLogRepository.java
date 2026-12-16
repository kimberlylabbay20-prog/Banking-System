package com.kbank.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Append-only KYC audit log. Stores references and outcomes only — never identity document data.
 */
@Repository
public class KycAuditLogRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public KycAuditLogRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void log(Long customerId,
                    Long userId,
                    Long kycSessionId,
                    String action,
                    String actorType,
                    String actorId,
                    String outcome,
                    String message,
                    String detailsJson) {
        jdbc.update("""
                INSERT INTO kyc_audit_logs
                    (customer_id, user_id, kyc_session_id, action, actor_type, actor_id,
                     outcome, message, details)
                VALUES
                    (:customerId, :userId, :kycSessionId, :action, :actorType, :actorId,
                     :outcome, :message, CAST(:details AS jsonb))
                """, new MapSqlParameterSource()
                .addValue("customerId", customerId)
                .addValue("userId", userId)
                .addValue("kycSessionId", kycSessionId)
                .addValue("action", action)
                .addValue("actorType", actorType)
                .addValue("actorId", actorId)
                .addValue("outcome", outcome)
                .addValue("message", message)
                .addValue("details", detailsJson));
    }
}
