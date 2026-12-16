package com.kbank.controller;

import com.kbank.dto.AdminAccountResponse;
import com.kbank.dto.AdminCustomerResponse;
import com.kbank.dto.TransactionPageResponse;
import com.kbank.service.AdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/customers")
    public ResponseEntity<List<AdminCustomerResponse>> listCustomers() {
        return ResponseEntity.ok(adminService.listCustomers());
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<AdminAccountResponse>> listAccounts() {
        return ResponseEntity.ok(adminService.listAccounts());
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<AdminAccountResponse> getAccount(@PathVariable Long accountId) {
        return ResponseEntity.ok(adminService.getAccount(accountId));
    }

    @GetMapping("/transactions")
    public ResponseEntity<TransactionPageResponse> listTransactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.listTransactions(page, size));
    }

    @PutMapping("/accounts/{accountId}/freeze")
    public ResponseEntity<AdminAccountResponse> freeze(@PathVariable Long accountId) {
        return ResponseEntity.ok(adminService.freeze(accountId));
    }

    @PutMapping("/accounts/{accountId}/unfreeze")
    public ResponseEntity<AdminAccountResponse> unfreeze(@PathVariable Long accountId) {
        return ResponseEntity.ok(adminService.unfreeze(accountId));
    }

    @PutMapping("/accounts/{accountId}/close")
    public ResponseEntity<AdminAccountResponse> close(@PathVariable Long accountId) {
        return ResponseEntity.ok(adminService.close(accountId));
    }
}