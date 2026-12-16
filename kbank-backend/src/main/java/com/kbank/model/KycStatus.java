package com.kbank.model;

public enum KycStatus {
    NOT_STARTED,
    IN_PROGRESS,
    IN_REVIEW,
    APPROVED,
    DECLINED,
    ABANDONED,
    EXPIRED,
    KYC_EXPIRED;

    public static KycStatus fromDiditStatus(String value) {
        if (value == null || value.isBlank()) {
            return NOT_STARTED;
        }
        String normalized = value.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        return switch (normalized) {
            case "NOT_STARTED" -> NOT_STARTED;
            case "IN_PROGRESS" -> IN_PROGRESS;
            case "IN_REVIEW", "PENDING_REVIEW" -> IN_REVIEW;
            case "APPROVED" -> APPROVED;
            case "DECLINED", "REJECTED" -> DECLINED;
            case "ABANDONED" -> ABANDONED;
            case "EXPIRED" -> EXPIRED;
            case "KYC_EXPIRED" -> KYC_EXPIRED;
            default -> throw new IllegalArgumentException("Unsupported Didit status: " + value);
        };
    }

    public boolean canStartNewSession() {
        return this == NOT_STARTED || this == DECLINED || this == ABANDONED || this == EXPIRED || this == KYC_EXPIRED;
    }
}
