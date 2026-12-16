package com.kbank.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Thin Thymeleaf page controller. These pages are static shells only: they
 * contain no business data. All data is fetched client-side from the REST API
 * (/api/**), which remains the source of truth for authentication,
 * authorization, validation and banking rules.
 */
@Controller
public class PageController {

    @GetMapping("/")
    public String home() {
        return "redirect:/dashboard";
    }

    // ---- shared ----

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String register() {
        return "register";
    }

    // ---- customer ----

    @GetMapping("/dashboard")
    public String dashboard() {
        return "customer/dashboard";
    }

    @GetMapping("/accounts")
    public String accounts() {
        return "customer/accounts";
    }

    @GetMapping("/accounts/{accountId}")
    public String accountDetail(@PathVariable Long accountId) {
        return "customer/account-detail";
    }

    @GetMapping("/accounts/{accountId}/balance")
    public String balance(@PathVariable Long accountId) {
        return "customer/balance";
    }

    @GetMapping("/accounts/{accountId}/deposit")
    public String deposit(@PathVariable Long accountId) {
        return "customer/deposit";
    }

    @GetMapping("/accounts/{accountId}/withdraw")
    public String withdraw(@PathVariable Long accountId) {
        return "customer/withdraw";
    }

    @GetMapping("/transfer")
    public String transfer() {
        return "customer/transfer";
    }

    @GetMapping("/transactions")
    public String transactions() {
        return "customer/transactions";
    }

    @GetMapping("/profile")
    public String profile() {
        return "customer/profile";
    }

    // ---- admin ----

    @GetMapping("/admin")
    public String adminDashboard() {
        return "admin/dashboard";
    }

    @GetMapping("/admin/customers")
    public String adminCustomers() {
        return "admin/customers";
    }

    @GetMapping("/admin/accounts")
    public String adminAccounts() {
        return "admin/accounts";
    }

    @GetMapping("/admin/accounts/{accountId}")
    public String adminAccountDetail(@PathVariable Long accountId) {
        return "admin/account-detail";
    }

    @GetMapping("/admin/transactions")
    public String adminTransactions() {
        return "admin/transactions";
    }
}