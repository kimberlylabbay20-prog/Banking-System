package com.kbank.ui.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies post-login routing decisions. Unknown and missing roles must never
 * fall back to an authenticated portal.
 */
class SessionRoleTest {

    @Test
    void adminRoleRoutesToAdminPortal() {
        assertEquals(SessionRole.Destination.ADMIN, SessionRole.destinationFor("ADMIN"));
        assertTrue(SessionRole.isAdmin("ADMIN"));
        assertFalse(SessionRole.isCustomer("ADMIN"));
    }

    @Test
    void customerRoleRoutesToCustomerPortal() {
        assertEquals(SessionRole.Destination.CUSTOMER, SessionRole.destinationFor("CUSTOMER"));
        assertTrue(SessionRole.isCustomer("CUSTOMER"));
        assertFalse(SessionRole.isAdmin("CUSTOMER"));
    }

    @Test
    void unknownRoleIsDenied() {
        assertEquals(SessionRole.Destination.DENIED, SessionRole.destinationFor("TELLER"));
        assertEquals(SessionRole.Destination.DENIED, SessionRole.destinationFor("SUPER_ADMIN"));
    }

    @Test
    void nullRoleIsDenied() {
        assertEquals(SessionRole.Destination.DENIED, SessionRole.destinationFor(null));
    }

    @Test
    void blankRoleIsDenied() {
        assertEquals(SessionRole.Destination.DENIED, SessionRole.destinationFor(""));
        assertEquals(SessionRole.Destination.DENIED, SessionRole.destinationFor("   "));
    }

    @Test
    void roleMatchingIgnoresCaseAndSurroundingWhitespace() {
        assertEquals(SessionRole.Destination.ADMIN, SessionRole.destinationFor(" admin "));
        assertEquals(SessionRole.Destination.CUSTOMER, SessionRole.destinationFor("customer"));
    }
}
