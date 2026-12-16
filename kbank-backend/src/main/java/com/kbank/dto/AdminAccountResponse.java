package com.kbank.dto;

import com.kbank.model.AccountOwnerView;

import java.math.BigDecimal;

public class AdminAccountResponse {

    private Long id;
    private Long customerId;
    private String accountNumber;
    private String accountType;
    private BigDecimal balance;
    private String status;
    private String customerFirstName;
    private String customerLastName;

    public static AdminAccountResponse from(AccountOwnerView view) {
        AdminAccountResponse response = new AdminAccountResponse();
        response.setId(view.getAccountId());
        response.setCustomerId(view.getCustomerId());
        response.setAccountNumber(view.getAccountNumber());
        response.setAccountType(view.getAccountType().name());
        response.setBalance(view.getBalance());
        response.setStatus(view.getStatus().name());
        response.setCustomerFirstName(view.getFirstName());
        response.setCustomerLastName(view.getLastName());
        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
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

    public String getCustomerFirstName() {
        return customerFirstName;
    }

    public void setCustomerFirstName(String customerFirstName) {
        this.customerFirstName = customerFirstName;
    }

    public String getCustomerLastName() {
        return customerLastName;
    }

    public void setCustomerLastName(String customerLastName) {
        this.customerLastName = customerLastName;
    }
}