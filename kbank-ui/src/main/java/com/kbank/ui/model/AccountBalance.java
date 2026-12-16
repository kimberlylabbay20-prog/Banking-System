package com.kbank.ui.model;

import java.math.BigDecimal;

/**
 * Response of GET /api/accounts/{accountId}/balance.
 * <p>
 * Mirrors the backend {@code AccountBalanceResponse}.
 */
public class AccountBalance {

    private Long accountId;
    private String accountNumber;
    private BigDecimal balance;

    public AccountBalance() {
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }
}
