package com.kbank.repository;

import com.kbank.model.Account;
import com.kbank.model.AccountOwnerView;
import com.kbank.model.AccountStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountRepository {

    Account create(Account account);

    Optional<Account> findById(Long id);

    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findByCustomerId(Long customerId);

    List<AccountOwnerView> findAllWithOwner();

    Optional<AccountOwnerView> findWithOwner(Long accountId);

    Optional<BigDecimal> getBalance(Long accountId);

    boolean updateStatus(Long id, AccountStatus status);

    boolean freeze(Long id);

    boolean unfreeze(Long id);

    boolean close(Long id);

    int withdraw(Long id, BigDecimal amount);

    int deposit(Long id, BigDecimal amount);

    boolean updateBalance(Long id, BigDecimal balance);

    Optional<Account> findByIdForUpdate(Long id);

    Optional<Account> findByAccountNumberForUpdate(String accountNumber);
}