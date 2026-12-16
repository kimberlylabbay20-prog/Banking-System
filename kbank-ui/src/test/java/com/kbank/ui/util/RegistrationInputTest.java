package com.kbank.ui.util;

import com.kbank.ui.model.RegistrationRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies client-side registration checks mirror the existing backend DTO
 * constraints without inventing new account rules.
 */
class RegistrationInputTest {

    @Test
    void validCustomerDetailsAreAccepted() {
        RegistrationRequest request = new RegistrationRequest(
                "Kimberly Labbay", "kimberly@example.com", "Password1!",
                "Kimberly", null, "Labbay", null, null);

        assertNull(RegistrationInput.validate(request, "Password1!"));
    }

    @Test
    void shortUsernameIsRejected() {
        RegistrationRequest request = valid("ab");

        assertTrue(RegistrationInput.validate(request, "Password1!").contains("Username"));
    }

    @Test
    void invalidEmailIsRejected() {
        RegistrationRequest request = valid("customer1");
        RegistrationRequest bad = new RegistrationRequest(
                request.username(), "not-an-email", request.password(),
                request.firstName(), request.middleName(), request.lastName(),
                request.phone(), request.address());

        assertTrue(RegistrationInput.validate(bad, "Password1!").contains("email"));
    }

    @Test
    void passwordLengthAndConfirmationAreRejected() {
        RegistrationRequest shortPassword = new RegistrationRequest(
                "customer1", "customer1@example.com", "short",
                "Kimberly", null, "Labbay", null, null);
        assertTrue(RegistrationInput.validate(shortPassword, "short").contains("Password"));

        RegistrationRequest request = valid("customer1");
        assertTrue(RegistrationInput.validate(request, "Different1!").contains("do not match"));
    }

    @Test
    void requiredNamesAreRejected() {
        RegistrationRequest request = new RegistrationRequest(
                "customer1", "customer1@example.com", "Password1!",
                "", null, "Labbay", null, null);

        assertTrue(RegistrationInput.validate(request, "Password1!").contains("First name"));
    }

    private static RegistrationRequest valid(String username) {
        return new RegistrationRequest(
                username, username + "@example.com", "Password1!",
                "Kimberly", null, "Labbay", null, null);
    }
}
