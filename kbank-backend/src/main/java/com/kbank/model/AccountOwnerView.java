package com.kbank.model;

import java.math.BigDecimal;

public class AccountOwnerView {

    private final Long accountId;
    private final String accountNumber;
    private final AccountType accountType;
    private final BigDecimal balance;
    private final AccountStatus status;
    private final Long customerId;
    private final Long userId;
    private final String firstName;
    private final String lastName;

    public AccountOwnerView(Long accountId, String accountNumber, AccountType accountType,
                            BigDecimal balance, AccountStatus status,
                            Long customerId, Long userId, String firstName, String lastName) {
        this.accountId = accountId;
        this.accountNumber = accountNumber;
        this.accountType = accountType;
        this.balance = balance;
        this.status = status;
        this.customerId = customerId;
        this.userId = userId;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }
}