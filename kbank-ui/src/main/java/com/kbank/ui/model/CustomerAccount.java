package com.kbank.ui.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Customer-owned account from GET /api/accounts, POST /api/accounts and
 * GET /api/accounts/{accountId}.
 * <p>
 * Field names mirror the backend {@code AccountResponse} exactly. The balance
 * is never defaulted in the model; a missing value stays {@code null} so the
 * UI can distinguish "not provided" from a real zero balance.
 */
public class CustomerAccount {

    private Long id;
    private String accountNumber;
    private String accountType;
    private BigDecimal balance;
    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public CustomerAccount() {
    }

    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(status);
    }

    public boolean isFrozen() {
        return "FROZEN".equalsIgnoreCase(status);
    }

    public boolean isClosed() {
        return "CLOSED".equalsIgnoreCase(status);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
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
