package com.kbank.repository;

import com.kbank.model.Account;
import com.kbank.model.AccountOwnerView;
import com.kbank.model.AccountStatus;
import com.kbank.model.AccountType;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcAccountRepository implements AccountRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAccountRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String BASE_COLUMNS =
            "id, customer_id, account_number, account_type, balance, status, created_at, updated_at";

    private static final RowMapper<Account> ACCOUNT_ROW_MAPPER = (rs, rowNum) -> {
        Account account = new Account();
        account.setId(rs.getLong("id"));
        account.setCustomerId(rs.getLong("customer_id"));
        account.setAccountNumber(rs.getString("account_number"));
        account.setAccountType(AccountType.valueOf(rs.getString("account_type")));
        account.setBalance(rs.getBigDecimal("balance"));
        account.setStatus(AccountStatus.valueOf(rs.getString("status")));
        account.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
        account.setUpdatedAt(rs.getObject("updated_at", java.time.OffsetDateTime.class));
        return account;
    };

    private static final RowMapper<AccountOwnerView> ACCOUNT_OWNER_ROW_MAPPER = (rs, rowNum) -> new AccountOwnerView(
            rs.getLong("account_id"),
            rs.getString("account_number"),
            AccountType.valueOf(rs.getString("account_type")),
            rs.getBigDecimal("balance"),
            AccountStatus.valueOf(rs.getString("status")),
            rs.getLong("customer_id"),
            rs.getLong("user_id"),
            rs.getString("first_name"),
            rs.getString("last_name"));

    @Override
    public Account create(Account account) {
        String sql = """
                INSERT INTO accounts (customer_id, account_number, account_type, balance, status)
                VALUES (:customerId, :accountNumber, :accountType, :balance, :status)
                RETURNING id, created_at, updated_at
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("customerId", account.getCustomerId())
                .addValue("accountNumber", account.getAccountNumber())
                .addValue("accountType", account.getAccountType().name())
                .addValue("balance", account.getBalance())
                .addValue("status", account.getStatus().name());
        Account created = jdbc.queryForObject(sql, params, (rs, rowNum) -> {
            Account mapped = new Account();
            mapped.setId(rs.getLong("id"));
            mapped.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
            mapped.setUpdatedAt(rs.getObject("updated_at", java.time.OffsetDateTime.class));
            return mapped;
        });
        account.setId(created.getId());
        account.setCreatedAt(created.getCreatedAt());
        account.setUpdatedAt(created.getUpdatedAt());
        return account;
    }

    @Override
    public Optional<Account> findById(Long id) {
        return queryForOptionalAccount(
                "SELECT " + BASE_COLUMNS + " FROM accounts WHERE id = :id",
                new MapSqlParameterSource("id", id));
    }

    @Override
    public Optional<Account> findByAccountNumber(String accountNumber) {
        return queryForOptionalAccount(
                "SELECT " + BASE_COLUMNS + " FROM accounts WHERE account_number = :accountNumber",
                new MapSqlParameterSource("accountNumber", accountNumber));
    }

    @Override
    public List<Account> findByCustomerId(Long customerId) {
        String sql = "SELECT " + BASE_COLUMNS + " FROM accounts WHERE customer_id = :customerId "
                + "ORDER BY created_at ASC, id ASC";
        return jdbc.query(sql, new MapSqlParameterSource("customerId", customerId), ACCOUNT_ROW_MAPPER);
    }

    @Override
    public List<AccountOwnerView> findAllWithOwner() {
        String sql = """
                SELECT a.id              AS account_id,
                       a.account_number,
                       a.account_type,
                       a.balance,
                       a.status,
                       c.id              AS customer_id,
                       c.user_id,
                       c.first_name,
                       c.last_name
                FROM accounts a
                JOIN customers c ON c.id = a.customer_id
                ORDER BY a.id ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource(), ACCOUNT_OWNER_ROW_MAPPER);
    }

    @Override
    public Optional<AccountOwnerView> findWithOwner(Long accountId) {
        String sql = """
                SELECT a.id              AS account_id,
                       a.account_number,
                       a.account_type,
                       a.balance,
                       a.status,
                       c.id              AS customer_id,
                       c.user_id,
                       c.first_name,
                       c.last_name
                FROM accounts a
                JOIN customers c ON c.id = a.customer_id
                WHERE a.id = :accountId
                """;
        MapSqlParameterSource params = new MapSqlParameterSource("accountId", accountId);
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, params, ACCOUNT_OWNER_ROW_MAPPER));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<BigDecimal> getBalance(Long accountId) {
        String sql = "SELECT balance FROM accounts WHERE id = :id";
        MapSqlParameterSource params = new MapSqlParameterSource("id", accountId);
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, params, BigDecimal.class));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public boolean updateStatus(Long id, AccountStatus status) {
        String sql = "UPDATE accounts SET status = :status, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = :id";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("status", status.name());
        return jdbc.update(sql, params) > 0;
    }

    @Override
    public boolean freeze(Long id) {
        String sql = "UPDATE accounts SET status = 'FROZEN', updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = :id AND status = 'ACTIVE'";
        return jdbc.update(sql, new MapSqlParameterSource("id", id)) > 0;
    }

    @Override
    public boolean unfreeze(Long id) {
        String sql = "UPDATE accounts SET status = 'ACTIVE', updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = :id AND status = 'FROZEN'";
        return jdbc.update(sql, new MapSqlParameterSource("id", id)) > 0;
    }

    @Override
    public boolean close(Long id) {
        String sql = "UPDATE accounts SET status = 'CLOSED', updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = :id AND status <> 'CLOSED'";
        return jdbc.update(sql, new MapSqlParameterSource("id", id)) > 0;
    }

    @Override
    public int withdraw(Long id, BigDecimal amount) {
        String sql = """
                UPDATE accounts
                SET balance = balance - :amount, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id AND balance >= :amount AND status = 'ACTIVE'
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("amount", amount);
        return jdbc.update(sql, params);
    }

    @Override
    public int deposit(Long id, BigDecimal amount) {
        String sql = """
                UPDATE accounts
                SET balance = balance + :amount, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id AND status = 'ACTIVE'
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("amount", amount);
        return jdbc.update(sql, params);
    }

    @Override
    public boolean updateBalance(Long id, BigDecimal balance) {
        String sql = "UPDATE accounts SET balance = :balance, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = :id";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("balance", balance);
        return jdbc.update(sql, params) > 0;
    }

    @Override
    public Optional<Account> findByIdForUpdate(Long id) {
        return queryForOptionalAccount(
                "SELECT " + BASE_COLUMNS + " FROM accounts WHERE id = :id FOR UPDATE",
                new MapSqlParameterSource("id", id));
    }

    @Override
    public Optional<Account> findByAccountNumberForUpdate(String accountNumber) {
        return queryForOptionalAccount(
                "SELECT " + BASE_COLUMNS + " FROM accounts WHERE account_number = :accountNumber FOR UPDATE",
                new MapSqlParameterSource("accountNumber", accountNumber));
    }

    private Optional<Account> queryForOptionalAccount(String sql, MapSqlParameterSource params) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, params, ACCOUNT_ROW_MAPPER));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}