package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.UserSession;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Verifies the profile loading/ready/error state transitions and the honest
 * handling of missing identity data.
 */
class CustomerProfileModelTest {

    @Test
    void startsLoading() {
        CustomerProfileModel model = new CustomerProfileModel();

        assertEquals(CustomerProfileModel.State.LOADING, model.state());
        assertNull(model.profile());
        assertNull(model.identity());
        assertNull(model.errorMessage());
        assertEquals("—", model.username());
        assertEquals("—", model.email());
        assertEquals("—", model.role());
        assertEquals("—", model.accountStatus());
    }

    @Test
    void loadedProfileAndIdentityBecomeReady() {
        CustomerProfileModel model = new CustomerProfileModel();

        model.loaded(profile(), identity());

        assertEquals(CustomerProfileModel.State.READY, model.state());
        assertEquals("Jane", model.profile().getFirstName());
        assertEquals("customer1", model.username());
        assertEquals("jane@example.com", model.email());
        assertEquals("CUSTOMER", model.role());
        assertEquals("ACTIVE", model.accountStatus());
        assertNull(model.errorMessage());
    }

    @Test
    void missingIdentityIsShownAsDashWithoutInventingData() {
        CustomerProfileModel model = new CustomerProfileModel();

        model.loaded(profile(), null);

        assertEquals(CustomerProfileModel.State.READY, model.state());
        assertEquals("—", model.username());
        assertEquals("—", model.email());
        assertEquals("—", model.role());
        assertEquals("—", model.accountStatus());
    }

    @Test
    void missingProfileIsAnError() {
        CustomerProfileModel model = new CustomerProfileModel();

        model.loaded(null, identity());

        assertEquals(CustomerProfileModel.State.ERROR, model.state());
        assertNull(model.profile());
        assertEquals("Profile information is not available.", model.errorMessage());
    }

    @Test
    void failureClearsDataAndExplainsWhy() {
        CustomerProfileModel model = new CustomerProfileModel();
        model.loaded(profile(), identity());

        model.failed("Unable to reach the MERIDIAN server. Please try again later.");

        assertEquals(CustomerProfileModel.State.ERROR, model.state());
        assertNull(model.profile());
        assertNull(model.identity());
        assertEquals("Unable to reach the MERIDIAN server. Please try again later.",
                model.errorMessage());
        assertEquals("—", model.username());
    }

    @Test
    void blankFailureUsesSafeFallback() {
        CustomerProfileModel model = new CustomerProfileModel();

        model.failed("   ");

        assertEquals("Something went wrong. Please try again.", model.errorMessage());
    }

    @Test
    void loadingResetsReadyData() {
        CustomerProfileModel model = new CustomerProfileModel();
        model.loaded(profile(), identity());

        model.loading();

        assertEquals(CustomerProfileModel.State.LOADING, model.state());
        assertNull(model.profile());
        assertNull(model.identity());
        assertNull(model.errorMessage());
    }

    private static CustomerProfile profile() {
        CustomerProfile profile = new CustomerProfile();
        profile.setId(10L);
        profile.setUserId(2L);
        profile.setFirstName("Jane");
        profile.setMiddleName("M");
        profile.setLastName("Doe");
        profile.setPhone("555-0100");
        profile.setAddress("1 Main St");
        return profile;
    }

    private static UserSession identity() {
        UserSession identity = new UserSession();
        identity.setId(2L);
        identity.setUsername("customer1");
        identity.setEmail("jane@example.com");
        identity.setRole("CUSTOMER");
        identity.setStatus("ACTIVE");
        return identity;
    }
}
