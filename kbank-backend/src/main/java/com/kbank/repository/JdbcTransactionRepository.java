package com.kbank.repository;

import com.kbank.model.Transaction;
import com.kbank.model.TransactionType;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcTransactionRepository implements TransactionRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcTransactionRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String BASE_COLUMNS =
            "id, reference_number, account_id, related_account_id, transaction_type, amount, "
            + "balance_before, balance_after, description, created_at";

    private static final RowMapper<Transaction> TRANSACTION_ROW_MAPPER = (rs, rowNum) -> {
        Transaction transaction = new Transaction();
        transaction.setId(rs.getLong("id"));
        transaction.setReferenceNumber(rs.getString("reference_number"));
        transaction.setAccountId(rs.getLong("account_id"));
        long relatedAccountId = rs.getLong("related_account_id");
        transaction.setRelatedAccountId(rs.wasNull() ? null : relatedAccountId);
        transaction.setTransactionType(TransactionType.valueOf(rs.getString("transaction_type")));
        transaction.setAmount(rs.getBigDecimal("amount"));
        transaction.setBalanceBefore(rs.getBigDecimal("balance_before"));
        transaction.setBalanceAfter(rs.getBigDecimal("balance_after"));
        transaction.setDescription(rs.getString("description"));
        transaction.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
        return transaction;
    };

    @Override
    public Transaction insert(Transaction transaction) {
        String sql = """
                INSERT INTO transactions (
                    reference_number, account_id, related_account_id, transaction_type,
                    amount, balance_before, balance_after, description
                )
                VALUES (
                    :referenceNumber, :accountId, :relatedAccountId, :transactionType,
                    :amount, :balanceBefore, :balanceAfter, :description
                )
                RETURNING id, created_at
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("referenceNumber", transaction.getReferenceNumber())
                .addValue("accountId", transaction.getAccountId())
                .addValue("relatedAccountId", transaction.getRelatedAccountId())
                .addValue("transactionType", transaction.getTransactionType().name())
                .addValue("amount", transaction.getAmount())
                .addValue("balanceBefore", transaction.getBalanceBefore())
                .addValue("balanceAfter", transaction.getBalanceAfter())
                .addValue("description", transaction.getDescription());
        Transaction created = jdbc.queryForObject(sql, params,
                (rs, rowNum) -> {
                    Transaction t = new Transaction();
                    t.setId(rs.getLong("id"));
                    t.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
                    return t;
                });
        transaction.setId(created.getId());
        transaction.setCreatedAt(created.getCreatedAt());
        return transaction;
    }

    @Override
    public Optional<Transaction> findById(Long id) {
        return queryForOptional(
                "SELECT " + BASE_COLUMNS + " FROM transactions WHERE id = :id",
                new MapSqlParameterSource("id", id));
    }

    @Override
    public List<Transaction> findByAccountId(Long accountId) {
        String sql = "SELECT " + BASE_COLUMNS
                + " FROM transactions WHERE account_id = :accountId "
                + "ORDER BY created_at DESC, id DESC";
        return jdbc.query(sql, new MapSqlParameterSource("accountId", accountId), TRANSACTION_ROW_MAPPER);
    }

    @Override
    public List<Transaction> findByAccountId(Long accountId, int limit, long offset) {
        String sql = "SELECT " + BASE_COLUMNS
                + " FROM transactions WHERE account_id = :accountId "
                + "ORDER BY created_at DESC, id DESC "
                + "LIMIT :limit OFFSET :offset";
        MapSqlParameterSource params = new MapSqlParameterSource("accountId", accountId)
                .addValue("limit", limit)
                .addValue("offset", offset);
        return jdbc.query(sql, params, TRANSACTION_ROW_MAPPER);
    }

    @Override
    public long countByAccountId(Long accountId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions WHERE account_id = :accountId",
                new MapSqlParameterSource("accountId", accountId), Long.class);
        return count.longValue();
    }

    @Override
    public List<Transaction> findAll(int limit, long offset) {
        String sql = "SELECT " + BASE_COLUMNS
                + " FROM transactions "
                + "ORDER BY created_at DESC, id DESC "
                + "LIMIT :limit OFFSET :offset";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("limit", limit)
                .addValue("offset", offset);
        return jdbc.query(sql, params, TRANSACTION_ROW_MAPPER);
    }

    @Override
    public long countAll() {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(1) FROM transactions",
                new MapSqlParameterSource(), Long.class);
        return count.longValue();
    }

    private Optional<Transaction> queryForOptional(String sql, MapSqlParameterSource params) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, params, TRANSACTION_ROW_MAPPER));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}