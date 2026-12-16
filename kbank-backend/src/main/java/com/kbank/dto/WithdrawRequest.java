package com.kbank.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class WithdrawRequest {

    @NotNull
    @Positive
    @Digits(integer = 17, fraction = 2)
    @DecimalMax(value = "99999999999999999.99")
    private BigDecimal amount;

    @Size(max = 255)
    private String description;

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}