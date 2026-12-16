package com.kbank.ui.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies how the UI turns HTTP error responses into safe, user-facing
 * messages. Prefers the backend's own {@code "message"} body; falls back to
 * fixed text per status code; never leaks tokens or stack traces.
 */
class ApiErrorMappingTest {

    @Test
    void prefersBackendMessageBody() {
        assertEquals("Invalid credentials",
                ApiClient.resolveMessage(401, "{\"message\":\"Invalid credentials\"}"));
        assertEquals("Access denied",
                ApiClient.resolveMessage(403, "{\"message\":\"Access denied\"}"));
    }

    @Test
    void mapsAuthFailureFallback() {
        assertEquals("Authentication failed. Please check your credentials and try again.",
                ApiClient.resolveMessage(401, "not-json-at-all"));
    }

    @Test
    void mapsPermissionDenialFallbackForAnyRole() {
        assertEquals("Access denied. You do not have permission to perform this action.",
                ApiClient.resolveMessage(403, null));
    }

    @Test
    void mapsNotFoundFallback() {
        assertEquals("The requested item could not be found.",
                ApiClient.resolveMessage(404, null));
    }

    @Test
    void mapsValidationErrorFallback() {
        assertEquals("The request could not be processed. Please check the input and try again.",
                ApiClient.resolveMessage(400, null));
    }

    @Test
    void mapsGenericServerErrorsToSafeText() {
        for (int code : new int[]{500, 502, 503, 504}) {
            assertEquals("The server returned an error (HTTP " + code + ").",
                    ApiClient.resolveMessage(code, "<html>stack trace would leak secrets here</html>"));
        }
    }

    @Test
    void mapsNullBodySafely() {
        assertEquals("Access denied. You do not have permission to perform this action.",
                ApiClient.resolveMessage(403, null));
    }

    @Test
    void connectionFailuresAreFlagged() {
        ApiException exception = new ApiException(-1,
                "Unable to reach the MERIDIAN server at http://localhost:8080. Check that the backend is running.");
        assertTrue(exception.isConnectionFailure());
        assertTrue(exception.statusCode() < 0);
    }

    @Test
    void httpFailuresAreNotConnectionFailures() {
        ApiException exception = new ApiException(401, "Authentication failed");
        assertFalse(exception.isConnectionFailure());
        assertEquals(401, exception.statusCode());
    }
}