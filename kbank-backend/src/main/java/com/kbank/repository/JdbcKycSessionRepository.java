package com.kbank.repository;

import com.kbank.model.KycSession;
import com.kbank.model.KycStatus;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

@Repository
public class JdbcKycSessionRepository implements KycSessionRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcKycSessionRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<KycSession> MAPPER = (rs, rowNum) -> {
        KycSession s = new KycSession();
        s.setId(rs.getLong("id"));
        s.setCustomerId(rs.getLong("customer_id"));
        s.setUserId(rs.getLong("user_id"));
        s.setWorkflowId(rs.getString("workflow_id"));
        s.setVendorData(rs.getString("vendor_data"));
        s.setDiditSessionId(rs.getString("didit_session_id"));
        s.setDiditSessionToken(rs.getString("didit_session_token"));
        long sessionNumber = rs.getLong("session_number");
        s.setSessionNumber(rs.wasNull() ? null : sessionNumber);
        s.setVerificationUrl(rs.getString("verification_url"));
        String status = rs.getString("status");
        s.setStatus(status == null ? null : KycStatus.valueOf(status));
        s.setDecision(rs.getString("decision"));
        s.setDecisionReason(rs.getString("decision_reason"));
        s.setDiditCreatedAt(rs.getObject("didit_created_at", OffsetDateTime.class));
        s.setDiditExpiresAt(rs.getObject("didit_expires_at", OffsetDateTime.class));
        s.setLastEventId(rs.getString("last_event_id"));
        s.setLastEventType(rs.getString("last_event_type"));
        s.setLastEventAt(rs.getObject("last_event_at", OffsetDateTime.class));
        s.setLastWebhookReceivedAt(rs.getObject("last_webhook_received_at", OffsetDateTime.class));
        s.setDecisionPayload(rs.getString("decision_payload"));
        s.setMetadata(rs.getString("metadata"));
        s.setCreatedAt(rs.getObject("created_at", OffsetDateTime.class));
        s.setUpdatedAt(rs.getObject("updated_at", OffsetDateTime.class));
        return s;
    };

    @Override
    public KycSession save(KycSession session) {
        String sql = """
                INSERT INTO kyc_sessions (customer_id, user_id, workflow_id, vendor_data, status, metadata)
                VALUES (:customerId, :userId, :workflowId, :vendorData, :status, CAST(:metadata AS jsonb))
                RETURNING id, created_at, updated_at
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("customerId", session.getCustomerId())
                .addValue("userId", session.getUserId())
                .addValue("workflowId", session.getWorkflowId())
                .addValue("vendorData", session.getVendorData())
                .addValue("status", session.getStatus().name())
                .addValue("metadata", session.getMetadata());
        KycSession created = jdbc.queryForObject(sql, params, (rs, rowNum) -> {
            KycSession s = new KycSession();
            s.setId(rs.getLong("id"));
            s.setCreatedAt(rs.getObject("created_at", OffsetDateTime.class));
            s.setUpdatedAt(rs.getObject("updated_at", OffsetDateTime.class));
            return s;
        });
        session.setId(created.getId());
        session.setCreatedAt(created.getCreatedAt());
        session.setUpdatedAt(created.getUpdatedAt());
        return session;
    }

    @Override
    public Optional<KycSession> findById(Long id) {
        return queryOne("SELECT * FROM kyc_sessions WHERE id = :id", new MapSqlParameterSource("id", id));
    }

    @Override
    public Optional<KycSession> findByCustomerId(Long customerId) {
        return queryOne("SELECT * FROM kyc_sessions WHERE customer_id = :customerId", new MapSqlParameterSource("customerId", customerId));
    }

    @Override
    public Optional<KycSession> findByUserId(Long userId) {
        return queryOne("SELECT * FROM kyc_sessions WHERE user_id = :userId ORDER BY updated_at DESC LIMIT 1", new MapSqlParameterSource("userId", userId));
    }

    @Override
    public Optional<KycSession> findByDiditSessionId(String diditSessionId) {
        return queryOne("SELECT * FROM kyc_sessions WHERE didit_session_id = :diditSessionId", new MapSqlParameterSource("diditSessionId", diditSessionId));
    }

    @Override
    public void clearDiditReferences(Long sessionId) {
        jdbc.update("""
                UPDATE kyc_sessions
                SET didit_session_id = NULL,
                    didit_session_token = NULL,
                    verification_url = NULL,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """, new MapSqlParameterSource("id", sessionId));
    }

    @Override
    public void resetForRestart(KycSession session) {
        jdbc.update("""
                UPDATE kyc_sessions
                SET workflow_id = :workflowId,
                    vendor_data = :vendorData,
                    didit_session_id = NULL,
                    didit_session_token = NULL,
                    session_number = NULL,
                    verification_url = NULL,
                    status = :status,
                    decision = NULL,
                    decision_reason = NULL,
                    didit_created_at = NULL,
                    didit_expires_at = NULL,
                    last_event_id = NULL,
                    last_event_type = NULL,
                    last_event_at = NULL,
                    last_webhook_received_at = NULL,
                    decision_payload = NULL,
                    metadata = CAST(:metadata AS jsonb),
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """, new MapSqlParameterSource()
                .addValue("id", session.getId())
                .addValue("workflowId", session.getWorkflowId())
                .addValue("vendorData", session.getVendorData())
                .addValue("status", session.getStatus().name())
                .addValue("metadata", session.getMetadata()));
    }

    @Override
    public void updateAfterCreate(KycSession session) {
        String sql = """
                UPDATE kyc_sessions
                SET didit_session_id = :diditSessionId,
                    didit_session_token = :diditSessionToken,
                    session_number = :sessionNumber,
                    verification_url = :verificationUrl,
                    status = :status,
                    didit_created_at = :diditCreatedAt,
                    didit_expires_at = :diditExpiresAt,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("id", session.getId())
                .addValue("diditSessionId", session.getDiditSessionId())
                .addValue("diditSessionToken", session.getDiditSessionToken())
                .addValue("sessionNumber", session.getSessionNumber())
                .addValue("verificationUrl", session.getVerificationUrl())
                .addValue("status", session.getStatus().name())
                .addValue("diditCreatedAt", session.getDiditCreatedAt())
                .addValue("diditExpiresAt", session.getDiditExpiresAt()));
    }

    @Override
    public void updateStatusFromWebhook(KycSession session) {
        String sql = """
                UPDATE kyc_sessions
                SET status = :status,
                    decision = :decision,
                    decision_reason = :decisionReason,
                    last_event_id = :lastEventId,
                    last_event_type = :lastEventType,
                    last_event_at = :lastEventAt,
                    last_webhook_received_at = :lastWebhookReceivedAt,
                    decision_payload = CAST(:decisionPayload AS jsonb),
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("id", session.getId())
                .addValue("status", session.getStatus().name())
                .addValue("decision", session.getDecision())
                .addValue("decisionReason", session.getDecisionReason())
                .addValue("lastEventId", session.getLastEventId())
                .addValue("lastEventType", session.getLastEventType())
                .addValue("lastEventAt", session.getLastEventAt())
                .addValue("lastWebhookReceivedAt", session.getLastWebhookReceivedAt())
                .addValue("decisionPayload", session.getDecisionPayload()));
    }

    private Optional<KycSession> queryOne(String sql, MapSqlParameterSource params) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, params, MAPPER));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}
