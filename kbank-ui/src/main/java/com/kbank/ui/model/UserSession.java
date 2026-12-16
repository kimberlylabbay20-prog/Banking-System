package com.kbank.ui.model;

/**
 * Authenticated user identity returned by GET /api/me. The role decides
 * whether the signed-in user may enter the admin portal.
 */
public class UserSession {

    private Long id;
    private String username;
    private String email;
    private String role;
    private String status;

    public UserSession() {
    }

    public boolean isAdmin() {
        return role != null && "ADMIN".equalsIgnoreCase(role.trim());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}