package com.kbank.service;

import com.kbank.dto.AdminAccountResponse;
import com.kbank.dto.AdminCustomerResponse;
import com.kbank.dto.TransactionPageResponse;
import com.kbank.dto.TransactionResponse;
import com.kbank.exception.InvalidAccountStateException;
import com.kbank.exception.ResourceNotFoundException;
import com.kbank.model.Account;
import com.kbank.model.AccountOwnerView;
import com.kbank.model.AccountStatus;
import com.kbank.repository.AccountRepository;
import com.kbank.repository.CustomerRepository;
import com.kbank.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminService {

    private static final int MAX_PAGE_SIZE = 100;

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public AdminService(CustomerRepository customerRepository,
                        AccountRepository accountRepository,
                        TransactionRepository transactionRepository) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminCustomerResponse> listCustomers() {
        return customerRepository.findAllWithUser().stream()
                .map(AdminCustomerResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminAccountResponse> listAccounts() {
        return accountRepository.findAllWithOwner().stream()
                .map(AdminAccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminAccountResponse getAccount(Long accountId) {
        return AdminAccountResponse.from(requireOwnerView(accountId));
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse listTransactions(int page, int size) {
        int normalizedPage = Math.max(page, 0);
        int normalizedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        long offset = (long) normalizedPage * normalizedSize;

        long totalElements = transactionRepository.countAll();
        int totalPages = (int) Math.ceil((double) totalElements / normalizedSize);

        List<TransactionResponse> transactions = transactionRepository.findAll(normalizedSize, offset).stream()
                .map(TransactionResponse::from)
                .toList();

        return TransactionPageResponse.from(transactions, totalElements, totalPages,
                normalizedPage, normalizedSize);
    }

    @Transactional
    public AdminAccountResponse freeze(Long accountId) {
        requireAccount(accountId);
        if (!accountRepository.freeze(accountId)) {
            AccountStatus status = requireAccount(accountId).getStatus();
            if (status == AccountStatus.CLOSED) {
                throw new InvalidAccountStateException("Closed accounts cannot be frozen");
            }
            if (status == AccountStatus.FROZEN) {
                throw new InvalidAccountStateException("Account is already frozen");
            }
            throw new InvalidAccountStateException("Unable to freeze account");
        }
        return AdminAccountResponse.from(requireOwnerView(accountId));
    }

    @Transactional
    public AdminAccountResponse unfreeze(Long accountId) {
        requireAccount(accountId);
        if (!accountRepository.unfreeze(accountId)) {
            AccountStatus status = requireAccount(accountId).getStatus();
            if (status == AccountStatus.CLOSED) {
                throw new InvalidAccountStateException("Closed accounts cannot be reopened");
            }
            if (status == AccountStatus.ACTIVE) {
                throw new InvalidAccountStateException("Account is not frozen");
            }
            throw new InvalidAccountStateException("Unable to unfreeze account");
        }
        return AdminAccountResponse.from(requireOwnerView(accountId));
    }

    @Transactional
    public AdminAccountResponse close(Long accountId) {
        requireAccount(accountId);
        if (!accountRepository.close(accountId)) {
            AccountStatus status = requireAccount(accountId).getStatus();
            if (status == AccountStatus.CLOSED) {
                throw new InvalidAccountStateException("Account is already closed");
            }
            throw new InvalidAccountStateException("Unable to close account");
        }
        return AdminAccountResponse.from(requireOwnerView(accountId));
    }

    private Account requireAccount(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    private AccountOwnerView requireOwnerView(Long accountId) {
        return accountRepository.findWithOwner(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}