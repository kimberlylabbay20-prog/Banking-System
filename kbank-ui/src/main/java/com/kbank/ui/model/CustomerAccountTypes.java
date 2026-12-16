package com.kbank.ui.model;

import java.util.List;
import java.util.Locale;

/**
 * Account types accepted by the backend {@code AccountType} enum. The UI must
 * never offer a type the backend cannot create.
 */
public final class CustomerAccountTypes {

    public static final List<String> SUPPORTED = List.of("SAVINGS", "CHECKING");

    private CustomerAccountTypes() {
    }

    /**
     * Normalizes a selected type to the backend enum spelling, or returns
     * {@code null} when it is not a supported backend value.
     */
    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return SUPPORTED.contains(normalized) ? normalized : null;
    }

    public static boolean isSupported(String value) {
        return normalize(value) != null;
    }

    /**
     * Human-readable label for a backend account type.
     */
    public static String display(String value) {
        String normalized = normalize(value);
        if (normalized == null) {
            return value == null || value.isBlank() ? "—" : value;
        }
        return normalized.charAt(0) + normalized.substring(1).toLowerCase(Locale.ROOT);
    }
}
