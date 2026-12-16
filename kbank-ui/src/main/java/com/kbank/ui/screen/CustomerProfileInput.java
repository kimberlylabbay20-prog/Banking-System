package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.CustomerProfileUpdate;

import java.util.Objects;

/**
 * Validated, normalised values for the customer profile form.
 * <p>
 * The rules mirror the backend {@code UpdateCustomerRequest}: first and last
 * name are required and at most 100 characters, the middle name is at most 100,
 * the phone is at most 30 and the address is at most 255. Optional fields that
 * are blank become {@code null} instead of being sent as empty strings.
 */
public record CustomerProfileInput(String firstName,
                                   String middleName,
                                   String lastName,
                                   String phone,
                                   String address) {

    private static final int NAME_MAX = 100;
    private static final int PHONE_MAX = 30;
    private static final int ADDRESS_MAX = 255;

    public static CustomerProfileInput validate(String firstNameText,
                                                String middleNameText,
                                                String lastNameText,
                                                String phoneText,
                                                String addressText) {
        String firstName = trimToNull(firstNameText);
        if (firstName == null) {
            throw new IllegalArgumentException("Enter your first name.");
        }
        requireMax(firstName, NAME_MAX, "First name must be 100 characters or fewer.");

        String lastName = trimToNull(lastNameText);
        if (lastName == null) {
            throw new IllegalArgumentException("Enter your last name.");
        }
        requireMax(lastName, NAME_MAX, "Last name must be 100 characters or fewer.");

        String middleName = trimToNull(middleNameText);
        if (middleName != null) {
            requireMax(middleName, NAME_MAX, "Middle name must be 100 characters or fewer.");
        }

        String phone = trimToNull(phoneText);
        if (phone != null) {
            requireMax(phone, PHONE_MAX, "Phone must be 30 characters or fewer.");
        }

        String address = trimToNull(addressText);
        if (address != null) {
            requireMax(address, ADDRESS_MAX, "Address must be 255 characters or fewer.");
        }

        return new CustomerProfileInput(firstName, middleName, lastName, phone, address);
    }

    public CustomerProfileUpdate toUpdate() {
        CustomerProfileUpdate update = new CustomerProfileUpdate();
        update.setFirstName(firstName);
        update.setMiddleName(middleName);
        update.setLastName(lastName);
        update.setPhone(phone);
        update.setAddress(address);
        return update;
    }

    /**
     * True when the form matches the currently loaded profile, so the UI does
     * not send an unnecessary write.
     */
    public boolean matches(CustomerProfile profile) {
        if (profile == null) {
            return false;
        }
        return Objects.equals(firstName, trimToNull(profile.getFirstName()))
                && Objects.equals(middleName, trimToNull(profile.getMiddleName()))
                && Objects.equals(lastName, trimToNull(profile.getLastName()))
                && Objects.equals(phone, trimToNull(profile.getPhone()))
                && Objects.equals(address, trimToNull(profile.getAddress()));
    }

    private static void requireMax(String value, int max, String message) {
        if (value.length() > max) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
