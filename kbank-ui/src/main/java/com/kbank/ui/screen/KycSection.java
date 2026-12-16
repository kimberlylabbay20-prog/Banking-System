package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.StatusBadge;
import com.kbank.ui.model.KycSession;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.UiErrors;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Customer-facing identity verification section. Backend owns KYC status and
 * returns the hosted Didit URL; the UI never sees API keys or webhook secrets.
 */
public final class KycSection extends VBox {

    private final Label statusValue = new Label();
    private final Label detailValue = new Label("Identity verification is not started.");
    private final Label updatedValue = new Label("Last update: -");
    private final Label messageLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button startButton = KButton.primary("Start Verification");
    private final Button refreshButton = KButton.outline("Refresh Status");

    private KycSession current;

    public KycSection() {
        setSpacing(12);
        getStyleClass().add("kb-section");

        Label title = new Label("Identity Verification (KYC)");
        title.getStyleClass().add("kb-section-title");

        Label subtitle = new Label(
                "Verify your identity through Didit sandbox. KYC status is separate from your bank account status.");
        subtitle.getStyleClass().add("kb-muted");
        subtitle.setWrapText(true);

        HBox statusRow = new HBox(10);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        Label statusLabel = new Label("Status:");
        statusLabel.getStyleClass().add("kb-detail-label");
        statusRow.getChildren().addAll(statusLabel, statusValue);

        detailValue.getStyleClass().add("kb-muted");
        detailValue.setWrapText(true);
        updatedValue.getStyleClass().add("kb-muted");

        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");
        spinner.setVisible(false);
        spinner.setManaged(false);

        messageLabel.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        messageLabel.setWrapText(true);

        startButton.setOnAction(e -> startVerification());
        refreshButton.setOnAction(e -> refresh());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(10, startButton, refreshButton, spacer, spinner);
        actions.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(title, subtitle, statusRow, detailValue, updatedValue, actions, messageLabel);

        refresh();
    }

    private void refresh() {
        setBusy(true, "Checking verification status...");
        Async.call(() -> ApplicationState.instance().api().getMyKyc(token()),
                this::render,
                this::renderError);
    }

    private void startVerification() {
        setBusy(true, "Creating a secure verification session...");
        Async.call(() -> ApplicationState.instance().api().startKyc(token()), session -> {
            render(session);
            if (session == null || session.getVerificationUrl() == null || session.getVerificationUrl().isBlank()) {
                setBusy(false, null);
                setMessage("The verification link is unavailable. Please refresh and try again.", true);
                return;
            }
            try {
                MainApp.openExternal(session.getVerificationUrl());
                setMessage("Verification opened in your browser. Complete the steps, then return here and refresh status.", false);
            } catch (Exception e) {
                Dialogs.info("Verification Link",
                        "Open this link in your browser to continue verification:\n" + session.getVerificationUrl());
                setMessage("Could not open your browser automatically. Use the link shown.", true);
            } finally {
                setBusy(false, null);
            }
        }, this::renderError);
    }

    private void render(KycSession session) {
        this.current = session;
        String status = session == null || session.getStatus() == null ? "NOT_STARTED" : session.getStatus();
        String label = displayStatus(status);

        statusValue.setText("");
        statusValue.setGraphic(StatusBadge.of(status, label));
        detailValue.setText(detailFor(status, session));

        String updated = session == null ? null
                : (session.getLastWebhookReceivedAt() != null
                    ? Formatters.date(session.getLastWebhookReceivedAt())
                    : Formatters.date(session.getUpdatedAt()));
        updatedValue.setText("Last update: " + (updated == null || updated.isBlank() ? "-" : updated));

        boolean canStart = session == null || session.isCanStart();
        startButton.setDisable(!canStart);
        startButton.setText(buttonLabel(status, session));
        setBusy(false, null);
        if (messageLabel.getText() == null || messageLabel.getText().isBlank()) {
            setMessage("Status comes from the verification service and may take a moment to update after completion.", false);
        }
    }

    private void renderError(ApiException error) {
        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }
        setBusy(false, null);
        setMessage(UiErrors.message(error), true);
        if (current == null) {
            statusValue.setText("");
            statusValue.setGraphic(StatusBadge.of(null, "Unavailable"));
            detailValue.setText("Could not load KYC status. Use Refresh Status to try again.");
        }
    }

    private void setBusy(boolean busy, String message) {
        spinner.setVisible(busy);
        spinner.setManaged(busy);
        refreshButton.setDisable(busy);
        startButton.setDisable(busy || (current != null && !current.isCanStart()));
        if (message != null) {
            setMessage(message, false);
        }
    }

    private void setMessage(String text, boolean error) {
        messageLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        messageLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        messageLabel.setText(text == null ? "" : text);
    }

    private static String displayStatus(String status) {
        if (status == null || status.isBlank()) return "Not started";
        return switch (status.trim().toUpperCase()) {
            case "NOT_STARTED" -> "Not started";
            case "IN_PROGRESS" -> "In progress";
            case "IN_REVIEW", "PENDING_REVIEW" -> "In review";
            case "APPROVED" -> "Approved";
            case "DECLINED", "REJECTED" -> "Declined";
            case "EXPIRED", "KYC_EXPIRED" -> "Expired";
            case "ABANDONED" -> "Abandoned";
            default -> status.replace('_', ' ');
        };
    }

    private static String detailFor(String status, KycSession session) {
        String normalized = status == null ? "NOT_STARTED" : status.trim().toUpperCase();
        boolean hasUrl = session != null && session.getVerificationUrl() != null && !session.getVerificationUrl().isBlank();
        return switch (normalized) {
            case "APPROVED" -> "Your identity verification was approved.";
            case "DECLINED", "REJECTED" -> "Your identity verification was declined. You may start a new verification session.";
            case "IN_REVIEW", "PENDING_REVIEW" -> "Your verification was submitted and is under review.";
            case "IN_PROGRESS", "NOT_STARTED" -> hasUrl
                    ? "A verification session is ready. Continue in your browser, then refresh status."
                    : "Start verification to open the secure Didit hosted flow.";
            case "EXPIRED", "KYC_EXPIRED", "ABANDONED" -> "The previous session is no longer active. You can start a new one.";
            default -> "Verification status is available. Refresh to check for updates.";
        };
    }

    private static String buttonLabel(String status, KycSession session) {
        String normalized = status == null ? "NOT_STARTED" : status.trim().toUpperCase();
        boolean hasUrl = session != null && session.getVerificationUrl() != null && !session.getVerificationUrl().isBlank();
        return switch (normalized) {
            case "APPROVED" -> "Verification Complete";
            case "IN_REVIEW", "PENDING_REVIEW" -> hasUrl ? "Open Verification Link" : "Verification In Review";
            case "IN_PROGRESS" -> hasUrl ? "Open Verification Link" : "Start Verification";
            case "NOT_STARTED" -> hasUrl ? "Continue Verification" : "Start Verification";
            case "DECLINED", "REJECTED", "EXPIRED", "KYC_EXPIRED", "ABANDONED" -> "Start New Verification";
            default -> "Start Verification";
        };
    }

    private String token() {
        return ApplicationState.instance().token();
    }
}
