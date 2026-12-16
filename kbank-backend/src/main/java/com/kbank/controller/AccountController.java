package com.kbank.controller;

import com.kbank.dto.AccountBalanceResponse;
import com.kbank.dto.AccountResponse;
import com.kbank.dto.CreateAccountRequest;
import com.kbank.dto.DepositRequest;
import com.kbank.dto.TransactionResponse;
import com.kbank.dto.WithdrawRequest;
import com.kbank.security.SecurityUserDetails;
import com.kbank.service.AccountService;
import com.kbank.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final TransactionService transactionService;

    public AccountController(AccountService accountService, TransactionService transactionService) {
        this.accountService = accountService;
        this.transactionService = transactionService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @AuthenticationPrincipal SecurityUserDetails principal,
            @Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.createAccount(principal, request));
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> listAccounts(
            @AuthenticationPrincipal SecurityUserDetails principal) {
        return ResponseEntity.ok(accountService.getCustomerAccounts(principal));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountResponse> getAccount(
            @AuthenticationPrincipal SecurityUserDetails principal,
            @PathVariable Long accountId) {
        return ResponseEntity.ok(accountService.getAccount(principal, accountId));
    }

    @GetMapping("/{accountId}/balance")
    public ResponseEntity<AccountBalanceResponse> getAccountBalance(
            @AuthenticationPrincipal SecurityUserDetails principal,
            @PathVariable Long accountId) {
        return ResponseEntity.ok(accountService.getAccountBalance(principal, accountId));
    }

    @PostMapping("/{accountId}/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal SecurityUserDetails principal,
            @PathVariable Long accountId,
            @Valid @RequestBody DepositRequest request) {
        return ResponseEntity.ok(transactionService.deposit(principal, accountId, request));
    }

    @PostMapping("/{accountId}/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal SecurityUserDetails principal,
            @PathVariable Long accountId,
            @Valid @RequestBody WithdrawRequest request) {
        return ResponseEntity.ok(transactionService.withdraw(principal, accountId, request));
    }
}