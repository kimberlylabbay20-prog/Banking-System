package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.UserSession;
import com.kbank.ui.util.Formatters;

/**
 * Presentation state for the customer profile. Free of JavaFX so loading,
 * ready and error transitions can be unit tested.
 * <p>
 * Profile fields come from GET /api/customers/me; username, email, role and
 * user status come from GET /api/me. Missing identity values are shown as an
 * em dash rather than invented.
 */
public final class CustomerProfileModel {

    public enum State {
        LOADING,
        READY,
        ERROR
    }

    private State state = State.LOADING;
    private CustomerProfile profile;
    private UserSession identity;
    private String errorMessage;

    public State state() {
        return state;
    }

    public CustomerProfile profile() {
        return profile;
    }

    public UserSession identity() {
        return identity;
    }

    public String errorMessage() {
        return errorMessage;
    }

    public String username() {
        return identity == null ? "—" : Formatters.nullable(identity.getUsername());
    }

    public String email() {
        return identity == null ? "—" : Formatters.nullable(identity.getEmail());
    }

    public String role() {
        return identity == null ? "—" : Formatters.nullable(identity.getRole());
    }

    public String accountStatus() {
        return identity == null ? "—" : Formatters.nullable(identity.getStatus());
    }

    public void loading() {
        state = State.LOADING;
        profile = null;
        identity = null;
        errorMessage = null;
    }

    public void loaded(CustomerProfile loadedProfile, UserSession loadedIdentity) {
        if (loadedProfile == null) {
            failed("Profile information is not available.");
            return;
        }
        profile = loadedProfile;
        identity = loadedIdentity;
        errorMessage = null;
        state = State.READY;
    }

    public void failed(String message) {
        state = State.ERROR;
        profile = null;
        identity = null;
        errorMessage = message == null || message.isBlank()
                ? "Something went wrong. Please try again."
                : message;
    }
}
