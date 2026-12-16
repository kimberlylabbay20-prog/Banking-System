package com.kbank.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DiditProperties {

    private final String apiBaseUrl;
    private final String apiKey;
    private final String workflowId;
    private final String webhookSecret;
    private final String webhookSecretPrevious;
    private final String callbackUrl;
    private final String environment;
    private final long webhookMaxSkewSeconds;

    public DiditProperties(
            @Value("${didit.api.base-url:https://verification.didit.me}") String apiBaseUrl,
            @Value("${didit.api.key:}") String apiKey,
            @Value("${didit.workflow.id:}") String workflowId,
            @Value("${didit.webhook.secret:}") String webhookSecret,
            @Value("${didit.webhook.secret.previous:}") String webhookSecretPrevious,
            @Value("${didit.callback.url:}") String callbackUrl,
            @Value("${didit.environment:sandbox}") String environment,
            @Value("${didit.webhook.max-skew-seconds:300}") long webhookMaxSkewSeconds) {
        this.apiBaseUrl = trimTrailingSlash(apiBaseUrl);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.workflowId = workflowId == null ? "" : workflowId.trim();
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
        this.webhookSecretPrevious = webhookSecretPrevious == null ? "" : webhookSecretPrevious.trim();
        this.callbackUrl = callbackUrl == null ? "" : callbackUrl.trim();
        this.environment = environment == null ? "sandbox" : environment.trim().toLowerCase();
        this.webhookMaxSkewSeconds = webhookMaxSkewSeconds;
    }

    public String getApiBaseUrl() { return apiBaseUrl; }
    public String getApiKey() { return apiKey; }
    public String getWorkflowId() { return workflowId; }
    public String getWebhookSecret() { return webhookSecret; }
    public String getWebhookSecretPrevious() { return webhookSecretPrevious; }
    public String getCallbackUrl() { return callbackUrl; }
    public String getEnvironment() { return environment; }
    public long getWebhookMaxSkewSeconds() { return webhookMaxSkewSeconds; }

    public boolean isConfiguredForSessionCreation() {
        return !apiKey.isBlank() && !workflowId.isBlank();
    }

    public boolean isWebhookConfigured() {
        return !webhookSecret.isBlank();
    }

    private static String trimTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            return "https://verification.didit.me";
        }
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
