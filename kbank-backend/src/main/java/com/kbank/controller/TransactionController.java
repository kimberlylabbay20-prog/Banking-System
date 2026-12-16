package com.kbank.controller;

import com.kbank.dto.TransactionPageResponse;
import com.kbank.dto.TransactionResponse;
import com.kbank.security.SecurityUserDetails;
import com.kbank.service.TransactionQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransactionController {

    private final TransactionQueryService transactionQueryService;

    public TransactionController(TransactionQueryService transactionQueryService) {
        this.transactionQueryService = transactionQueryService;
    }

    @GetMapping("/api/accounts/{accountId}/transactions")
    public TransactionPageResponse listByAccount(@AuthenticationPrincipal SecurityUserDetails principal,
                                                 @PathVariable Long accountId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return transactionQueryService.listByAccount(principal, accountId, page, size);
    }

    @GetMapping("/api/transactions/{transactionId}")
    public TransactionResponse getById(@AuthenticationPrincipal SecurityUserDetails principal,
                                       @PathVariable Long transactionId) {
        return transactionQueryService.getById(principal, transactionId);
    }
}