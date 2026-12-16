package com.kbank.ui.util;

import com.kbank.ui.api.ApiException;

import java.util.Locale;

/**
 * Turns {@link ApiException}s into safe, professional user-facing messages.
 * <p>
 * The backend remains the authority; this only decides what text a user sees
 * in the UI. Messages never contain stack traces, SQL, credentials, tokens or
 * internal server details.
 */
public final class UiErrors {

    private UiErrors() {
    }

    public static boolean isSessionExpired(ApiException error) {
        return error != null && error.statusCode() == 401;
    }

    public static String message(ApiException error) {
        if (error.isConnectionFailure()) {
            return "Unable to reach the MERIDIAN server. Please try again later.";
        }
        return switch (error.statusCode()) {
            case 401 -> "Your session expired. Please sign in again.";
            case 403 -> "You are not authorized to access this information.";
            case 404 -> "The requested item was not found.";
            case 400 -> "The request could not be processed. Please check the input and try again.";
            case 409 -> "The operation conflicts with the current state. Please refresh and try again.";
            case 500 -> "Something went wrong. Please try again.";
            default -> fallback(error);
        };
    }

    /**
     * Customer-specific 404 text used by the customer details view.
     */
    public static String customerNotFound() {
        return "Customer was not found.";
    }

    /**
     * Error text for a deposit or withdrawal. The backend uses 409 for both
     * "Insufficient balance" and "Account is not active"; those two known,
     * safe messages are translated into clearer customer text. Any other
     * status keeps the normal safe mapping.
     */
    public static String accountOperationMessage(ApiException error) {
        if (error == null) {
            return "Something went wrong. Please try again.";
        }
        if (error.statusCode() == 409) {
            String backend = error.getMessage();
            if (backend != null) {
                String normalized = backend.trim().toLowerCase(Locale.ROOT);
                if (normalized.contains("insufficient balance")) {
                    return "Insufficient balance. Enter a smaller amount.";
                }
                if (normalized.contains("not active")) {
                    return "This account is not active. Deposits and withdrawals are unavailable.";
                }
            }
        }
        return message(error);
    }

    /**
     * Error text for a customer transfer. The backend uses 409 for insufficient
     * funds and inactive source/destination accounts, and 404 for missing
     * accounts. Those known, safe messages are translated into clearer text.
     */
    public static String transferMessage(ApiException error) {
        if (error == null) {
            return "Something went wrong. Please try again.";
        }
        String backend = error.getMessage();
        String normalized = backend == null ? "" : backend.trim().toLowerCase(Locale.ROOT);

        if (error.statusCode() == 409) {
            if (normalized.contains("source account is not active")) {
                return "The source account is not active. Choose an active account.";
            }
            if (normalized.contains("destination account is not active")) {
                return "The destination account is not active. "
                        + "Transfers can only be sent to an active account.";
            }
            if (normalized.contains("insufficient balance")) {
                return "Insufficient balance. Enter a smaller amount.";
            }
            if (normalized.contains("different")) {
                return "Source and destination accounts must be different.";
            }
        }
        if (error.statusCode() == 404) {
            if (normalized.contains("source account")) {
                return "The source account was not found.";
            }
            if (normalized.contains("destination account")) {
                return "The destination account was not found.";
            }
        }
        return message(error);
    }

    private static String fallback(ApiException error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) {
            return "Something went wrong. Please try again.";
        }
        return message;
    }
}