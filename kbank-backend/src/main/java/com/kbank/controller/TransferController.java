package com.kbank.controller;

import com.kbank.dto.TransferRequest;
import com.kbank.dto.TransferResponse;
import com.kbank.security.SecurityUserDetails;
import com.kbank.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(@AuthenticationPrincipal SecurityUserDetails principal,
                                                     @Valid @RequestBody TransferRequest request) {
        return ResponseEntity.ok(transferService.transfer(principal, request));
    }
}