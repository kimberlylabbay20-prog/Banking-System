package com.kbank.ui;

import com.kbank.ui.model.UserSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the in-memory session lifecycle used by logout and session expiry.
 * No disk storage, real credentials or network calls are involved.
 */
class ApplicationStateTest {

    @AfterEach
    void clearSession() {
        ApplicationState.instance().clear();
    }

    @Test
    void logoutClearsTokenAndUser() {
        ApplicationState state = ApplicationState.instance();
        state.signIn("test-token", user("jane", "CUSTOMER"));
        assertTrue(state.hasSession());
        assertFalse(state.hasAdminSession());

        state.clear();

        assertNull(state.token(), "Token must be removed on logout");
        assertNull(state.user(), "User identity must be removed on logout");
        assertFalse(state.hasSession());
        assertFalse(state.hasAdminSession());
    }

    @Test
    void adminSessionIsClearedTheSameWay() {
        ApplicationState state = ApplicationState.instance();
        state.signIn("test-token", user("admin", "ADMIN"));
        assertTrue(state.hasAdminSession());

        state.clear();

        assertNull(state.token());
        assertNull(state.user());
        assertFalse(state.hasAdminSession());
    }

    private UserSession user(String username, String role) {
        UserSession user = new UserSession();
        user.setUsername(username);
        user.setRole(role);
        return user;
    }
}
