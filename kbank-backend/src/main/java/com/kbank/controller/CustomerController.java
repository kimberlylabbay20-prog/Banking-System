package com.kbank.controller;

import com.kbank.dto.CustomerResponse;
import com.kbank.dto.UpdateCustomerRequest;
import com.kbank.security.SecurityUserDetails;
import com.kbank.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/me")
    public ResponseEntity<CustomerResponse> getCustomerProfile(
            @AuthenticationPrincipal SecurityUserDetails principal) {
        return ResponseEntity.ok(customerService.getCustomerProfile(principal));
    }

    @PutMapping("/me")
    public ResponseEntity<CustomerResponse> updateCustomerProfile(
            @AuthenticationPrincipal SecurityUserDetails principal,
            @Valid @RequestBody UpdateCustomerRequest request) {
        return ResponseEntity.ok(customerService.updateCustomerProfile(principal, request));
    }
}