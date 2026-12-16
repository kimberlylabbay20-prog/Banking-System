package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.CustomerProfileUpdate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mirrors the backend UpdateCustomerRequest rules so obviously invalid data is
 * never submitted. The backend remains the final authority.
 */
class CustomerProfileInputTest {

    @Test
    void validInputIsTrimmedAndBlanksBecomeNull() {
        CustomerProfileInput input = CustomerProfileInput.validate(
                "  Jane ", "  M  ", " Doe ", " 555-0100 ", "   ");

        assertEquals("Jane", input.firstName());
        assertEquals("M", input.middleName());
        assertEquals("Doe", input.lastName());
        assertEquals("555-0100", input.phone());
        assertNull(input.address());
    }

    @Test
    void updateCarriesOnlyEditableBackendFields() {
        CustomerProfileUpdate update = CustomerProfileInput
                .validate("Jane", null, "Doe", null, "1 Main St")
                .toUpdate();

        assertEquals("Jane", update.getFirstName());
        assertNull(update.getMiddleName());
        assertEquals("Doe", update.getLastName());
        assertNull(update.getPhone());
        assertEquals("1 Main St", update.getAddress());
    }

    @Test
    void firstAndLastNameAreRequired() {
        assertMessage("Enter your first name.", () -> validate("", "", "Doe", null, null));
        assertMessage("Enter your first name.", () -> validate("   ", null, "Doe", null, null));
        assertMessage("Enter your last name.", () -> validate("Jane", null, "", null, null));
        assertMessage("Enter your last name.", () -> validate("Jane", null, "  ", null, null));
    }

    @Test
    void namesAcceptBackendMaximumLength() {
        String maxName = "a".repeat(100);

        CustomerProfileInput input = CustomerProfileInput.validate(
                maxName, maxName, maxName, null, null);

        assertEquals(maxName, input.firstName());
        assertEquals(maxName, input.middleName());
        assertEquals(maxName, input.lastName());
    }

    @Test
    void namesOverBackendMaximumAreRejected() {
        String tooLong = "a".repeat(101);

        assertMessage("First name must be 100 characters or fewer.",
                () -> validate(tooLong, null, "Doe", null, null));
        assertMessage("Last name must be 100 characters or fewer.",
                () -> validate("Jane", null, tooLong, null, null));
        assertMessage("Middle name must be 100 characters or fewer.",
                () -> validate("Jane", tooLong, "Doe", null, null));
    }

    @Test
    void phoneAcceptsMaximumAndRejectsLonger() {
        assertEquals("1".repeat(30), CustomerProfileInput
                .validate("Jane", null, "Doe", "1".repeat(30), null).phone());

        assertMessage("Phone must be 30 characters or fewer.",
                () -> validate("Jane", null, "Doe", "1".repeat(31), null));
    }

    @Test
    void addressAcceptsMaximumAndRejectsLonger() {
        assertEquals("a".repeat(255), CustomerProfileInput
                .validate("Jane", null, "Doe", null, "a".repeat(255)).address());

        assertMessage("Address must be 255 characters or fewer.",
                () -> validate("Jane", null, "Doe", null, "a".repeat(256)));
    }

    @Test
    void matchesDetectsUnchangedAndChangedProfiles() {
        CustomerProfile profile = profile("Jane", "M", "Doe", "555-0100", "1 Main St");

        assertTrue(CustomerProfileInput
                .validate(" Jane ", "M", "Doe", "555-0100", " 1 Main St ")
                .matches(profile));
        assertFalse(CustomerProfileInput
                .validate("Janet", "M", "Doe", "555-0100", "1 Main St")
                .matches(profile));
        assertFalse(CustomerProfileInput
                .validate("Jane", null, "Doe", "555-0100", "1 Main St")
                .matches(profile));
        assertFalse(CustomerProfileInput
                .validate("Jane", "M", "Doe", null, "1 Main St")
                .matches(profile));
    }

    @Test
    void matchesTreatsBlankProfileValuesAsMissing() {
        CustomerProfile profile = profile("Jane", "  ", "Doe", null, "   ");

        assertTrue(CustomerProfileInput
                .validate("Jane", null, "Doe", null, null)
                .matches(profile));
    }

    @Test
    void nullProfileNeverMatches() {
        assertFalse(CustomerProfileInput
                .validate("Jane", null, "Doe", null, null)
                .matches(null));
    }

    private static CustomerProfileInput validate(String first,
                                                 String middle,
                                                 String last,
                                                 String phone,
                                                 String address) {
        return CustomerProfileInput.validate(first, middle, last, phone, address);
    }

    private static void assertMessage(String expected, Runnable action) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, action::run);
        assertEquals(expected, error.getMessage());
    }

    private static CustomerProfile profile(String first,
                                           String middle,
                                           String last,
                                           String phone,
                                           String address) {
        CustomerProfile profile = new CustomerProfile();
        profile.setId(1L);
        profile.setUserId(2L);
        profile.setFirstName(first);
        profile.setMiddleName(middle);
        profile.setLastName(last);
        profile.setPhone(phone);
        profile.setAddress(address);
        return profile;
    }
}
