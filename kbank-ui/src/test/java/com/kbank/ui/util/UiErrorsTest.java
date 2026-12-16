package com.kbank.ui.util;

import com.kbank.ui.api.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies the screen-level error text the spec requires: 401 / 403 / 404 /
 * 500 all resolve to fixed, professional strings that never leak internals.
 */
class UiErrorsTest {

    @Test
    void detectsSessionExpiry() {
        assertEquals(true, UiErrors.isSessionExpired(new ApiException(401, "x")));
        assertEquals(false, UiErrors.isSessionExpired(new ApiException(403, "x")));
    }


    @Test
    void mapsSessionExpiry() {
        assertEquals("Your session expired. Please sign in again.",
                UiErrors.message(new ApiException(401, "anything")));
    }

    @Test
    void mapsForbidden() {
        assertEquals("You are not authorized to access this information.",
                UiErrors.message(new ApiException(403, "anything")));
    }

    @Test
    void mapsNotFound() {
        assertEquals("The requested item was not found.",
                UiErrors.message(new ApiException(404, "anything")));
    }

    @Test
    void mapsServerError() {
        assertEquals("Something went wrong. Please try again.",
                UiErrors.message(new ApiException(500, "anything")));
    }

    @Test
    void mapsValidationError() {
        assertEquals("The request could not be processed. Please check the input and try again.",
                UiErrors.message(new ApiException(400, "anything")));
    }

    @Test
    void mapsConflictError() {
        assertEquals("The operation conflicts with the current state. Please refresh and try again.",
                UiErrors.message(new ApiException(409, "anything")));
    }

    @Test
    void customerNotFoundUsesSpecText() {
        assertEquals("Customer was not found.", UiErrors.customerNotFound());
    }

    @Test
    void connectionFailuresGetConnectivityText() {
        assertEquals("Unable to reach the MERIDIAN server. Please try again later.",
                UiErrors.message(new ApiException(-1, "Unable to reach the MERIDIAN server at http://localhost:8080")));
    }

    @Test
    void unknownStatusFallsBackToSafeMessage() {
        assertEquals("Something went wrong. Please try again.",
                UiErrors.message(new ApiException(207, null)));
        assertEquals("Custom server text", UiErrors.message(new ApiException(207, "Custom server text")));
    }

    @Test
    void accountOperationMapsInsufficientBalance() {
        assertEquals("Insufficient balance. Enter a smaller amount.",
                UiErrors.accountOperationMessage(new ApiException(409, "Insufficient balance")));
    }

    @Test
    void accountOperationMapsInactiveAccount() {
        assertEquals("This account is not active. Deposits and withdrawals are unavailable.",
                UiErrors.accountOperationMessage(new ApiException(409, "Account is not active")));
    }

    @Test
    void accountOperationKeepsSafeConflictFallbackForUnknownMessages() {
        assertEquals("The operation conflicts with the current state. Please refresh and try again.",
                UiErrors.accountOperationMessage(new ApiException(409, "some internal detail")));
    }

    @Test
    void accountOperationUsesNormalMappingForOtherStatuses() {
        assertEquals("Your session expired. Please sign in again.",
                UiErrors.accountOperationMessage(new ApiException(401, "anything")));
        assertEquals("The requested item was not found.",
                UiErrors.accountOperationMessage(new ApiException(404, "anything")));
        assertEquals("Something went wrong. Please try again.",
                UiErrors.accountOperationMessage(null));
    }

    @Test
    void transferMapsInsufficientBalance() {
        assertEquals("Insufficient balance. Enter a smaller amount.",
                UiErrors.transferMessage(new ApiException(409, "Insufficient balance")));
    }

    @Test
    void transferMapsInactiveSourceAndDestinationSeparately() {
        assertEquals("The source account is not active. Choose an active account.",
                UiErrors.transferMessage(new ApiException(409, "Source account is not active")));
        assertEquals("The destination account is not active. "
                        + "Transfers can only be sent to an active account.",
                UiErrors.transferMessage(new ApiException(409, "Destination account is not active")));
    }

    @Test
    void transferMapsSameAccountConflict() {
        assertEquals("Source and destination accounts must be different.",
                UiErrors.transferMessage(new ApiException(409,
                        "Source and destination accounts must be different")));
    }

    @Test
    void transferMapsMissingAccountsSafely() {
        assertEquals("The source account was not found.",
                UiErrors.transferMessage(new ApiException(404, "Source account not found")));
        assertEquals("The destination account was not found.",
                UiErrors.transferMessage(new ApiException(404, "Destination account not found")));
    }

    @Test
    void transferFallsBackSafelyForUnknownAndConnectionFailures() {
        assertEquals("The operation conflicts with the current state. Please refresh and try again.",
                UiErrors.transferMessage(new ApiException(409, "some internal detail")));
        assertEquals("Something went wrong. Please try again.",
                UiErrors.transferMessage(new ApiException(500, "anything")));
        assertEquals("Unable to reach the MERIDIAN server. Please try again later.",
                UiErrors.transferMessage(new ApiException(-1, "connection refused")));
        assertEquals("Something went wrong. Please try again.",
                UiErrors.transferMessage(null));
    }
}