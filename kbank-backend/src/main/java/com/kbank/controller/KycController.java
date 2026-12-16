package com.kbank.controller;

import com.kbank.dto.KycSessionResponse;
import com.kbank.security.SecurityUserDetails;
import com.kbank.service.KycService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/kyc")
public class KycController {

    private final KycService kycService;

    public KycController(KycService kycService) {
        this.kycService = kycService;
    }

    @GetMapping("/me")
    public ResponseEntity<KycSessionResponse> getMyKyc(@AuthenticationPrincipal SecurityUserDetails principal) {
        return ResponseEntity.ok(kycService.getMyKyc(principal));
    }

    @PostMapping("/sessions")
    public ResponseEntity<KycSessionResponse> startKyc(@AuthenticationPrincipal SecurityUserDetails principal) {
        return ResponseEntity.ok(kycService.startMyKyc(principal));
    }
}
