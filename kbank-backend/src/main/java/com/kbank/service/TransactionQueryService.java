package com.kbank.service;

import com.kbank.dto.TransactionPageResponse;
import com.kbank.dto.TransactionResponse;
import com.kbank.exception.ResourceNotFoundException;
import com.kbank.exception.UnauthorizedAccountAccessException;
import com.kbank.model.Account;
import com.kbank.model.Customer;
import com.kbank.model.Transaction;
import com.kbank.repository.AccountRepository;
import com.kbank.repository.CustomerRepository;
import com.kbank.repository.TransactionRepository;
import com.kbank.security.SecurityUserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TransactionQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;

    public TransactionQueryService(AccountRepository accountRepository,
                                   CustomerRepository customerRepository,
                                   TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse listByAccount(SecurityUserDetails principal, Long accountId, int page, int size) {
        Customer customer = requireCustomer(principal);
        Account account = requireOwnedAccount(customer, accountId);

        int normalizedPage = Math.max(page, 0);
        int normalizedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        long offset = (long) normalizedPage * normalizedSize;

        long totalElements = transactionRepository.countByAccountId(account.getId());
        int totalPages = (int) Math.ceil((double) totalElements / normalizedSize);

        List<TransactionResponse> transactions = transactionRepository
                .findByAccountId(account.getId(), normalizedSize, offset).stream()
                .map(TransactionResponse::from)
                .toList();

        return TransactionPageResponse.from(transactions, totalElements, totalPages,
                normalizedPage, normalizedSize);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getById(SecurityUserDetails principal, Long transactionId) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
        Account account = accountRepository.findById(transaction.getAccountId())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        Customer customer = requireCustomer(principal);
        if (!customer.getId().equals(account.getCustomerId())) {
            // Hide existence of another customer's transaction to prevent ID enumeration.
            throw new ResourceNotFoundException("Transaction not found");
        }
        return TransactionResponse.from(transaction);
    }

    private Customer requireCustomer(SecurityUserDetails principal) {
        return customerRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
    }

    private Account requireOwnedAccount(Customer customer, Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        if (!customer.getId().equals(account.getCustomerId())) {
            throw new ResourceNotFoundException("Account not found");
        }
        return account;
    }
}