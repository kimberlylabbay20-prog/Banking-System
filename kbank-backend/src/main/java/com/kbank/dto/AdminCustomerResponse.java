package com.kbank.dto;

import com.kbank.model.CustomerAdminView;

import java.time.OffsetDateTime;

public class AdminCustomerResponse {

    private Long id;
    private Long userId;
    private String username;
    private String email;
    private String firstName;
    private String middleName;
    private String lastName;
    private String phone;
    private String address;
    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public static AdminCustomerResponse from(CustomerAdminView view) {
        AdminCustomerResponse response = new AdminCustomerResponse();
        response.setId(view.id());
        response.setUserId(view.userId());
        response.setUsername(view.username());
        response.setEmail(view.email());
        response.setFirstName(view.firstName());
        response.setMiddleName(view.middleName());
        response.setLastName(view.lastName());
        response.setPhone(view.phone());
        response.setAddress(view.address());
        response.setStatus(view.status().name());
        response.setCreatedAt(view.createdAt());
        response.setUpdatedAt(view.updatedAt());
        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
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

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getMiddleName() {
        return middleName;
    }

    public void setMiddleName(String middleName) {
        this.middleName = middleName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}