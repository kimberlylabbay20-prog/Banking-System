package com.kbank.ui.model;

/**
 * Request body for POST /api/auth/register.
 * <p>
 * Mirrors the backend {@code RegisterRequest}. The backend is authoritative for
 * validation, BCrypt hashing, role assignment and customer-profile creation;
 * this object only carries the values the user entered.
 *
 * @param username   required, 3 to 50 characters
 * @param email      required, valid email address
 * @param password   required, 8 to 72 characters
 * @param firstName  required, at most 100 characters
 * @param middleName optional, at most 100 characters
 * @param lastName   required, at most 100 characters
 * @param phone      optional, at most 30 characters
 * @param address    optional, at most 255 characters
 */
public record RegistrationRequest(
        String username,
        String email,
        String password,
        String firstName,
        String middleName,
        String lastName,
        String phone,
        String address) {
}
