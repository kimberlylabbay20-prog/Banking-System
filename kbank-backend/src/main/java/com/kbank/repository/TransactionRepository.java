package com.kbank.repository;

import com.kbank.model.Transaction;

import java.util.List;
import java.util.Optional;

public interface TransactionRepository {

    Transaction insert(Transaction transaction);

    Optional<Transaction> findById(Long id);

    List<Transaction> findByAccountId(Long accountId);

    List<Transaction> findByAccountId(Long accountId, int limit, long offset);

    long countByAccountId(Long accountId);

    List<Transaction> findAll(int limit, long offset);

    long countAll();
}