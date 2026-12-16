package com.kbank.ui.util;

import com.kbank.ui.model.RegistrationRequest;

/**
 * Client-side checks for the registration form. These mirror the existing
 * backend {@code RegisterRequest} constraints so users get immediate, safe
 * feedback; they never replace backend validation or authorization.
 */
public final class RegistrationInput {

    private RegistrationInput() {
    }

    /**
     * @return {@code null} when the input is acceptable, otherwise a safe
     *         message suitable for display in the form
     */
    public static String validate(RegistrationRequest request, String confirmation) {
        if (request == null) {
            return "Please complete the registration form.";
        }

        String username = text(request.username());
        String email = text(request.email());
        String password = request.password() == null ? "" : request.password();
        String first = text(request.firstName());
        String middle = text(request.middleName());
        String last = text(request.lastName());
        String phone = text(request.phone());
        String address = text(request.address());

        if (username.length() < 3 || username.length() > 50) {
            return "Username must be 3 to 50 characters.";
        }
        if (email.isBlank() || email.length() > 255 || !looksLikeEmail(email)) {
            return "Enter a valid email address.";
        }
        if (password.length() < 8 || password.length() > 72) {
            return "Password must be 8 to 72 characters.";
        }
        if (!password.equals(confirmation == null ? "" : confirmation)) {
            return "Passwords do not match.";
        }
        if (first.isBlank() || first.length() > 100) {
            return "First name is required (100 characters maximum).";
        }
        if (middle.length() > 100) {
            return "Middle name must be 100 characters or fewer.";
        }
        if (last.isBlank() || last.length() > 100) {
            return "Last name is required (100 characters maximum).";
        }
        if (phone.length() > 30) {
            return "Phone must be 30 characters or fewer.";
        }
        if (address.length() > 255) {
            return "Address must be 255 characters or fewer.";
        }
        return null;
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean looksLikeEmail(String email) {
        int at = email.indexOf('@');
        return at > 0 && at < email.length() - 1 && !email.contains(" ");
    }
}
