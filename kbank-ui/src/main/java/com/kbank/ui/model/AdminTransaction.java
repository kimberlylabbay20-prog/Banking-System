package com.kbank.ui.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Transaction record shared by the admin and customer transaction endpoints.
 * <p>
 * The backend returns the same {@code TransactionResponse} shape from
 * GET /api/admin/transactions, GET /api/accounts/{accountId}/transactions,
 * GET /api/transactions/{transactionId}, deposit and withdraw.
 */
public class AdminTransaction {

    private Long id;
    private String referenceNumber;
    private Long accountId;
    private Long relatedAccountId;
    private String transactionType;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private String description;
    private OffsetDateTime createdAt;

    public AdminTransaction() {
    }

    public boolean isCredit() {
        String type = transactionType == null ? "" : transactionType.toUpperCase();
        return "DEPOSIT".equals(type) || "TRANSFER_IN".equals(type);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public Long getRelatedAccountId() {
        return relatedAccountId;
    }

    public void setRelatedAccountId(Long relatedAccountId) {
        this.relatedAccountId = relatedAccountId;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getBalanceBefore() {
        return balanceBefore;
    }

    public void setBalanceBefore(BigDecimal balanceBefore) {
        this.balanceBefore = balanceBefore;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public void setBalanceAfter(BigDecimal balanceAfter) {
        this.balanceAfter = balanceAfter;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}