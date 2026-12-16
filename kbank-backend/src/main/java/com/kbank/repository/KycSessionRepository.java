package com.kbank.repository;

import com.kbank.model.KycSession;

import java.util.Optional;

public interface KycSessionRepository {
    KycSession save(KycSession session);
    Optional<KycSession> findById(Long id);
    Optional<KycSession> findByCustomerId(Long customerId);
    Optional<KycSession> findByUserId(Long userId);
    Optional<KycSession> findByDiditSessionId(String diditSessionId);
    void clearDiditReferences(Long sessionId);
    void resetForRestart(KycSession session);
    void updateAfterCreate(KycSession session);
    void updateStatusFromWebhook(KycSession session);
}
