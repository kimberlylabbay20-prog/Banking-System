package com.kbank.ui.util;

/**
 * Role checks and portal routing. The backend remains the authority on
 * authorization; this only decides which screens the signed-in user is shown.
 */
public final class SessionRole {

    /**
     * Portal a successfully authenticated user should enter.
     */
    public enum Destination {
        ADMIN,
        CUSTOMER,
        DENIED
    }

    private SessionRole() {
    }

    public static boolean isAdmin(String role) {
        return role != null && "ADMIN".equalsIgnoreCase(role.trim());
    }

    public static boolean isCustomer(String role) {
        return role != null && "CUSTOMER".equalsIgnoreCase(role.trim());
    }

    /**
     * Maps a backend role name to the portal that may be opened. Null, blank,
     * unknown and unsupported role values are denied rather than defaulted to
     * a portal.
     */
    public static Destination destinationFor(String role) {
        if (isAdmin(role)) {
            return Destination.ADMIN;
        }
        if (isCustomer(role)) {
            return Destination.CUSTOMER;
        }
        return Destination.DENIED;
    }
}
