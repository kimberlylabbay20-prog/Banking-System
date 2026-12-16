package com.kbank.ui.components;

import javafx.scene.control.Label;

/**
 * Pill-shaped status label. Color follows the status value (e.g. ACTIVE is
 * green, FROZEN is gold, LOCKED is red).
 */
public final class StatusBadge {

    private StatusBadge() {
    }

    public static Label of(String status) {
        return of(status, null);
    }

    public static Label of(String status, String fallback) {
        String text = (status == null || status.isBlank()) ? fallback : status;
        Label label = new Label(text == null ? "" : text);
        label.getStyleClass().add("kb-badge");
        label.getStyleClass().add(badgeClass(status));
        return label;
    }

    static String badgeClass(String status) {
        if (status == null) {
            return "kb-badge-neutral";
        }
        return switch (status.trim().toUpperCase()) {
            case "ACTIVE", "APPROVED" -> "kb-badge-success";
            case "FROZEN", "IN_REVIEW", "PENDING_REVIEW", "IN_PROGRESS" -> "kb-badge-warning";
            case "LOCKED", "CLOSED", "DECLINED", "REJECTED", "EXPIRED", "KYC_EXPIRED", "ABANDONED" -> "kb-badge-danger";
            case "INACTIVE", "NOT_STARTED" -> "kb-badge-neutral";
            default -> "kb-badge-neutral";
        };
    }
}