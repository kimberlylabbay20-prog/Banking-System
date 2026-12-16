package com.kbank.ui.api;

/**
 * Raised for any request/response problem encountered by the API client.
 * <p>
 * The message is always a safe, user-presentable string: the backend's own
 * {@code "message"} field when available, otherwise a fixed generic text.
 * Never carries tokens, passwords or stack details.
 */
public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int statusCode;

    public ApiException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    /**
     * HTTP status code, or a negative value for connectivity failures.
     */
    public int statusCode() {
        return statusCode;
    }

    public boolean isConnectionFailure() {
        return statusCode < 0;
    }
}