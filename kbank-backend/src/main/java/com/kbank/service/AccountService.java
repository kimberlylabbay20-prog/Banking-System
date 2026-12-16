package com.kbank.service;

import com.kbank.dto.AccountBalanceResponse;
import com.kbank.dto.AccountResponse;
import com.kbank.dto.CreateAccountRequest;
import com.kbank.exception.ResourceNotFoundException;
import com.kbank.model.Account;
import com.kbank.model.AccountStatus;
import com.kbank.model.Customer;
import com.kbank.repository.AccountRepository;
import com.kbank.repository.CustomerRepository;
import com.kbank.security.SecurityUserDetails;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;

@Service
public class AccountService {

    private static final int ACCOUNT_NUMBER_RANDOM_DIGITS = 12;
    private static final int MAX_ACCOUNT_NUMBER_ATTEMPTS = 5;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    public AccountService(AccountRepository accountRepository, CustomerRepository customerRepository) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
    }

    @Transactional
    public AccountResponse createAccount(SecurityUserDetails principal, CreateAccountRequest request) {
        Customer customer = customerRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        for (int attempt = 0; attempt < MAX_ACCOUNT_NUMBER_ATTEMPTS; attempt++) {
            String accountNumber = generateAccountNumber();
            if (accountRepository.findByAccountNumber(accountNumber).isPresent()) {
                continue;
            }
            Account account = new Account();
            account.setCustomerId(customer.getId());
            account.setAccountNumber(accountNumber);
            account.setAccountType(request.getAccountType());
            account.setBalance(BigDecimal.ZERO.setScale(2));
            account.setStatus(AccountStatus.ACTIVE);
            try {
                return AccountResponse.from(accountRepository.create(account));
            } catch (DuplicateKeyException e) {
            }
        }
        throw new IllegalStateException("Unable to generate a unique account number");
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getCustomerAccounts(SecurityUserDetails principal) {
        Customer customer = loadCustomer(principal);
        return accountRepository.findByCustomerId(customer.getId()).stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(SecurityUserDetails principal, Long accountId) {
        return AccountResponse.from(loadOwnedAccount(principal, accountId));
    }

    @Transactional(readOnly = true)
    public AccountBalanceResponse getAccountBalance(SecurityUserDetails principal, Long accountId) {
        Account account = loadOwnedAccount(principal, accountId);
        return new AccountBalanceResponse(account.getId(), account.getAccountNumber(), account.getBalance());
    }

    private Account loadOwnedAccount(SecurityUserDetails principal, Long accountId) {
        Customer customer = loadCustomer(principal);
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        if (!customer.getId().equals(account.getCustomerId())) {
            throw new ResourceNotFoundException("Account not found");
        }
        return account;
    }

    private Customer loadCustomer(SecurityUserDetails principal) {
        return customerRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
    }

    private String generateAccountNumber() {
        StringBuilder builder = new StringBuilder("KB");
        for (int i = 0; i < ACCOUNT_NUMBER_RANDOM_DIGITS; i++) {
            builder.append(SECURE_RANDOM.nextInt(10));
        }
        return builder.toString();
    }
}