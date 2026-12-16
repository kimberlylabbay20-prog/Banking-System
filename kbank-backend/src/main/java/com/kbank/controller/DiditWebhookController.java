package com.kbank.controller;

import com.kbank.service.KycService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/webhooks/didit")
public class DiditWebhookController {

    private final KycService kycService;

    public DiditWebhookController(KycService kycService) {
        this.kycService = kycService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> handle(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
            @RequestHeader(value = "X-Signature-V2", required = false) String signatureV2,
            @RequestHeader(value = "X-Signature", required = false) String signatureV1,
            @RequestHeader(value = "X-Signature-V2-Previous", required = false) String signatureV2Previous,
            @RequestHeader(value = "X-Signature-Previous", required = false) String signatureV1Previous) {
        // Signature and timestamp are verified inside the service before payload is trusted.
        kycService.handleWebhook(rawBody, timestamp, signatureV2, signatureV1, signatureV2Previous, signatureV1Previous);
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
