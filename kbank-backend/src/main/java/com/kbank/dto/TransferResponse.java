package com.kbank.dto;

import com.kbank.model.Account;

import java.math.BigDecimal;

public class TransferResponse {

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

    public static TransferResponse from(String sourceReferenceNumber,
                                        String destinationReferenceNumber,
                                        Account source,
                                        Account destination,
                                        BigDecimal amount,
                                        BigDecimal sourceBalanceBefore,
                                        BigDecimal sourceBalanceAfter,
                                        BigDecimal destinationBalanceBefore,
                                        BigDecimal destinationBalanceAfter,
                                        String description) {
        TransferResponse response = new TransferResponse();
        response.setSourceReferenceNumber(sourceReferenceNumber);
        response.setDestinationReferenceNumber(destinationReferenceNumber);
        response.setSourceAccountId(source.getId());
        response.setSourceAccountNumber(source.getAccountNumber());
        response.setDestinationAccountId(destination.getId());
        response.setDestinationAccountNumber(destination.getAccountNumber());
        response.setAmount(amount);
        response.setSourceBalanceBefore(sourceBalanceBefore);
        response.setSourceBalanceAfter(sourceBalanceAfter);
        response.setDestinationBalanceBefore(destinationBalanceBefore);
        response.setDestinationBalanceAfter(destinationBalanceAfter);
        response.setDescription(description);
        return response;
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