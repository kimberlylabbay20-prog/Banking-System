package com.kbank.ui.model;

import java.math.BigDecimal;

/**
 * Response of POST /api/transfers.
 * <p>
 * Field names mirror the backend {@code TransferResponse} exactly, including
 * both ledger reference numbers and the before/after balances for the source
 * and destination accounts.
 */
public class TransferResult {

    private String sourceReferenceNumber;
    private String destinationReferenceNumber;
    private Long sourceAccountId;
    private String sourceAccountNumber;
    private Long destinationAccountId;
    private String destinationAccountNumber;
    private BigDecimal amount;
    private BigDecimal sourceBalanceBefore;
    private BigDecimal sourceBalanceAfter;
    private BigDecimal destinationBalanceBefore;
    private BigDecimal destinationBalanceAfter;
    private String description;

    public TransferResult() {
    }

    public String getSourceReferenceNumber() {
        return sourceReferenceNumber;
    }

    public void setSourceReferenceNumber(String sourceReferenceNumber) {
        this.sourceReferenceNumber = sourceReferenceNumber;
    }

    public String getDestinationReferenceNumber() {
        return destinationReferenceNumber;
    }

    public void setDestinationReferenceNumber(String destinationReferenceNumber) {
        this.destinationReferenceNumber = destinationReferenceNumber;
    }

    public Long getSourceAccountId() {
        return sourceAccountId;
    }

    public void setSourceAccountId(Long sourceAccountId) {
        this.sourceAccountId = sourceAccountId;
    }

    public String getSourceAccountNumber() {
        return sourceAccountNumber;
    }

    public void setSourceAccountNumber(String sourceAccountNumber) {
        this.sourceAccountNumber = sourceAccountNumber;
    }

    public Long getDestinationAccountId() {
        return destinationAccountId;
    }

    public void setDestinationAccountId(Long destinationAccountId) {
        this.destinationAccountId = destinationAccountId;
    }

    public String getDestinationAccountNumber() {
        return destinationAccountNumber;
    }

    public void setDestinationAccountNumber(String destinationAccountNumber) {
        this.destinationAccountNumber = destinationAccountNumber;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getSourceBalanceBefore() {
        return sourceBalanceBefore;
    }

    public void setSourceBalanceBefore(BigDecimal sourceBalanceBefore) {
        this.sourceBalanceBefore = sourceBalanceBefore;
    }

    public BigDecimal getSourceBalanceAfter() {
        return sourceBalanceAfter;
    }

    public void setSourceBalanceAfter(BigDecimal sourceBalanceAfter) {
        this.sourceBalanceAfter = sourceBalanceAfter;
    }

    public BigDecimal getDestinationBalanceBefore() {
        return destinationBalanceBefore;
    }

    public void setDestinationBalanceBefore(BigDecimal destinationBalanceBefore) {
        this.destinationBalanceBefore = destinationBalanceBefore;
    }

    public BigDecimal getDestinationBalanceAfter() {
        return destinationBalanceAfter;
    }

    public void setDestinationBalanceAfter(BigDecimal destinationBalanceAfter) {
        this.destinationBalanceAfter = destinationBalanceAfter;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
