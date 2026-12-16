package com.kbank.ui.model;

/**
 * Response of POST /api/auth/login. Only the JWT itself matters to the client;
 * the token type and expiry are informational.
 */
public class LoginResult {

    private String token;
    private String tokenType;
    private long expiresInMs;

    public LoginResult() {
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getTokenType() {
        return tokenType;
    }

    public void setTokenType(String tokenType) {
        this.tokenType = tokenType;
    }

    public long getExpiresInMs() {
        return expiresInMs;
    }

    public void setExpiresInMs(long expiresInMs) {
        this.expiresInMs = expiresInMs;
    }
}