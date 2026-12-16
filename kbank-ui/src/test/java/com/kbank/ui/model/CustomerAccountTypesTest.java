package com.kbank.ui.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ensures the UI only offers account types the backend enum actually supports.
 */
class CustomerAccountTypesTest {

    @Test
    void supportedTypesAreExactlyTheBackendEnumValues() {
        assertEquals(List.of("SAVINGS", "CHECKING"), CustomerAccountTypes.SUPPORTED);
    }

    @Test
    void normalizeAcceptsSupportedTypesWithCaseAndWhitespace() {
        assertEquals("SAVINGS", CustomerAccountTypes.normalize(" savings "));
        assertEquals("CHECKING", CustomerAccountTypes.normalize("checking"));
    }

    @Test
    void unsupportedTypesAreRejected() {
        assertNull(CustomerAccountTypes.normalize("BUSINESS"));
        assertNull(CustomerAccountTypes.normalize(""));
        assertNull(CustomerAccountTypes.normalize(null));
        assertFalse(CustomerAccountTypes.isSupported("LOAN"));
        assertTrue(CustomerAccountTypes.isSupported("SAVINGS"));
    }

    @Test
    void displayUsesFriendlySupportedNames() {
        assertEquals("Savings", CustomerAccountTypes.display("SAVINGS"));
        assertEquals("Checking", CustomerAccountTypes.display(" checking "));
        assertEquals("—", CustomerAccountTypes.display(null));
    }
}
