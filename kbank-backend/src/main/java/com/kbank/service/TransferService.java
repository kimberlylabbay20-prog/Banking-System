package com.kbank.service;

import com.kbank.dto.TransferRequest;
import com.kbank.dto.TransferResponse;
import com.kbank.exception.AccountNotActiveException;
import com.kbank.exception.InsufficientBalanceException;
import com.kbank.exception.InvalidTransactionException;
import com.kbank.exception.ResourceNotFoundException;
import com.kbank.exception.SameAccountException;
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
public class TransferService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final TransactionRepository transactionRepository;

    public TransferService(AccountRepository accountRepository,
                           CustomerRepository customerRepository,
                           TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public TransferResponse transfer(SecurityUserDetails principal, TransferRequest request) {
        BigDecimal amount = requirePositiveAmount(request.getAmount());

        Customer customer = customerRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        Account source = accountRepository.findByAccountNumber(request.getSourceAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found"));
        Account destination = accountRepository.findByAccountNumber(request.getDestinationAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Destination account not found"));

        if (source.getId().equals(destination.getId())) {
            throw new SameAccountException("Source and destination accounts must be different");
        }
        if (!customer.getId().equals(source.getCustomerId())) {
            throw new ResourceNotFoundException("Source account not found");
        }

        Account lockedA;
        Account lockedB;
        if (source.getId() < destination.getId()) {
            lockedA = lock(source.getId());
            lockedB = lock(destination.getId());
        } else {
            lockedA = lock(destination.getId());
            lockedB = lock(source.getId());
        }
        Account lockedSource = lockedA.getId().equals(source.getId()) ? lockedA : lockedB;
        Account lockedDestination = lockedA.getId().equals(destination.getId()) ? lockedA : lockedB;

        if (lockedSource.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("Source account is not active");
        }
        if (lockedDestination.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException("Destination account is not active");
        }
        if (lockedSource.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }

        BigDecimal sourceBalanceAfter = lockedSource.getBalance().subtract(amount);
        BigDecimal destinationBalanceAfter = lockedDestination.getBalance().add(amount);

        int debited = accountRepository.withdraw(lockedSource.getId(), amount);
        if (debited == 0) {
            Account reloaded = accountRepository.findById(lockedSource.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Source account not found"));
            if (reloaded.getStatus() != AccountStatus.ACTIVE) {
                throw new AccountNotActiveException("Source account is not active");
            }
            throw new InsufficientBalanceException("Insufficient balance");
        }
        int credited = accountRepository.deposit(lockedDestination.getId(), amount);
        if (credited == 0) {
            throw new AccountNotActiveException("Destination account is not active");
        }

        String outReference = "TRANSFER_OUT-" + UUID.randomUUID();
        String inReference = "TRANSFER_IN-" + UUID.randomUUID();
        transactionRepository.insert(buildTransaction(outReference, lockedSource, lockedDestination,
                TransactionType.TRANSFER_OUT, amount, lockedSource.getBalance(), sourceBalanceAfter,
                request.getDescription()));
        transactionRepository.insert(buildTransaction(inReference, lockedDestination, lockedSource,
                TransactionType.TRANSFER_IN, amount, lockedDestination.getBalance(), destinationBalanceAfter,
                request.getDescription()));

        return TransferResponse.from(outReference, inReference, lockedSource, lockedDestination, amount,
                lockedSource.getBalance(), sourceBalanceAfter,
                lockedDestination.getBalance(), destinationBalanceAfter, request.getDescription());
    }

    private Account lock(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    private BigDecimal requirePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidTransactionException("Amount must be greater than zero");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private Transaction buildTransaction(String referenceNumber, Account account, Account related,
                                         TransactionType type, BigDecimal amount,
                                         BigDecimal balanceBefore, BigDecimal balanceAfter,
                                         String description) {
        Transaction transaction = new Transaction();
        transaction.setReferenceNumber(referenceNumber);
        transaction.setAccountId(account.getId());
        transaction.setRelatedAccountId(related.getId());
        transaction.setTransactionType(type);
        transaction.setAmount(amount);
        transaction.setBalanceBefore(balanceBefore);
        transaction.setBalanceAfter(balanceAfter);
        transaction.setDescription(description);
        return transaction;
    }
}