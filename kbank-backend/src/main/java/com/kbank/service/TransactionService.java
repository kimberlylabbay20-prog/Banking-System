package com.kbank.service;

import com.kbank.dto.DepositRequest;
import com.kbank.dto.TransactionResponse;
import com.kbank.dto.WithdrawRequest;
import com.kbank.exception.AccountNotActiveException;
import com.kbank.exception.InsufficientBalanceException;
import com.kbank.exception.InvalidTransactionException;
import com.kbank.exception.ResourceNotFoundException;
import com.kbank.model.Account;
import com.kbank.model.AccountStatus;
import com.kbank.model.Customer;
import com.kbank.model.Transaction;
import com.kbank.model.TransactionType;
import com.kbank.repository.AccountRepository;
import com.kbank.repository.CustomerRepository;
import com.kbank.repository.TransactionRepository;
import com.kbank.security.SecurityUserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;

    public TransactionService(AccountRepository accountRepository,
                              CustomerRepository customerRepository,
                              TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public TransactionResponse deposit(SecurityUserDetails principal, Long accountId, DepositRequest request) {
        Account account = requireOwnedActiveAccountForUpdate(principal, accountId);
        BigDecimal amount = requirePositiveAmount(request.getAmount());
        BigDecimal balanceBefore = account.getBalance();
        BigDecimal balanceAfter = balanceBefore.add(amount);

        int updated = accountRepository.deposit(accountId, amount);
        if (updated == 0) {
            throw new AccountNotActiveException("Account is not active");
        }

        Transaction transaction = new Transaction();
        transaction.setReferenceNumber(buildReferenceNumber(TransactionType.DEPOSIT));
        transaction.setAccountId(accountId);
        transaction.setRelatedAccountId(null);
        transaction.setTransactionType(TransactionType.DEPOSIT);
        transaction.setAmount(amount);
        transaction.setBalanceBefore(balanceBefore);
        transaction.setBalanceAfter(balanceAfter);
        transaction.setDescription(request.getDescription());
        return TransactionResponse.from(transactionRepository.insert(transaction));
    }

    @Transactional
    public TransactionResponse withdraw(SecurityUserDetails principal, Long accountId, WithdrawRequest request) {
        Account account = requireOwnedActiveAccountForUpdate(principal, accountId);
        BigDecimal amount = requirePositiveAmount(request.getAmount());
        BigDecimal balanceBefore = account.getBalance();
        if (balanceBefore.compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }

        int updated = accountRepository.withdraw(accountId, amount);
        if (updated == 0) {
            Account reloaded = accountRepository.findById(accountId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
            if (reloaded.getStatus() != AccountStatus.ACTIVE) {
                throw new AccountNotActiveException("Account is not active");
            }
            throw new InsufficientBalanceException("Insufficient balance");
        }

        BigDecimal balanceAfter = balanceBefore.subtract(amount);
        Transaction transaction = new Transaction();
        transaction.setReferenceNumber(buildReferenceNumber(TransactionType.WITHDRAWAL));
        transaction.setAccountId(accountId);
        transaction.setRelatedAccountId(null);
        transaction.setTransactionType(TransactionType.WITHDRAWAL);
        transaction.setAmount(amount);
        transaction.setBalanceBefore(balanceBefore);
        transaction.setBalanceAfter(balanceAfter);
        transaction.setDescription(request.getDescription());
        return TransactionResponse.from(transactionRepository.insert(transaction));
    }

    private Account requireOwnedActiveAccountForUpdate(SecurityUserDetails principal, Long accountId) {
        Customer customer = customerRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        if (!customer.getId().equals(account.getCustomerId())) {
            throw new ResourceNotFoundException("Account not found");
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("Account is not active");
        }
        return account;
    }

    private BigDecimal requirePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidTransactionException("Amount must be greater than zero");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String buildReferenceNumber(TransactionType type) {
        return type.name() + "-" + UUID.randomUUID();
    }
}