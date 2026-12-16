package com.kbank.ui;

import com.kbank.ui.api.ApiClient;
import com.kbank.ui.model.UserSession;

/**
 * Holds the authenticated session for the JavaFX application.
 * <p>
 * The JWT is kept only in active memory. It is never written to disk, never
 * logged, and never printed to the UI.
 */
public final class ApplicationState {

    private static final ApplicationState INSTANCE = new ApplicationState();

    private final ApiClient api;
    private volatile String token;
    private volatile UserSession user;

    private ApplicationState() {
        this.api = ApiClient.withDefault();
    }

    public static ApplicationState instance() {
        return INSTANCE;
    }

    public ApiClient api() {
        return api;
    }

    public boolean hasAdminSession() {
        String current = token;
        UserSession currentUser = user;
        return current != null && !current.isBlank() && currentUser != null && currentUser.isAdmin();
    }

    public boolean hasSession() {
        String current = token;
        UserSession currentUser = user;
        return current != null && !current.isBlank() && currentUser != null;
    }

    public synchronized String token() {
        return token;
    }

    public synchronized UserSession user() {
        return user;
    }

    public synchronized void setToken(String token) {
        this.token = token;
    }

    public synchronized void signIn(String token, UserSession user) {
        this.token = token;
        this.user = user;
    }

    public synchronized void clear() {
        this.token = null;
        this.user = null;
    }
}
