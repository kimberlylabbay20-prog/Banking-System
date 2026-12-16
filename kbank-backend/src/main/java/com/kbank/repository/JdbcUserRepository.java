package com.kbank.repository;

import com.kbank.model.User;
import com.kbank.model.UserStatus;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JdbcUserRepository implements UserRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcUserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<User> USER_ROW_MAPPER = (rs, rowNum) -> {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(com.kbank.model.Role.valueOf(rs.getString("role")));
        user.setStatus(UserStatus.valueOf(rs.getString("status")));
        user.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
        user.setUpdatedAt(rs.getObject("updated_at", java.time.OffsetDateTime.class));
        return user;
    };

    @Override
    public User save(User user) {
        String sql = """
                INSERT INTO users (username, email, password_hash, role, status)
                VALUES (:username, :email, :passwordHash, :role, :status)
                RETURNING id, created_at, updated_at
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("username", user.getUsername())
                .addValue("email", user.getEmail())
                .addValue("passwordHash", user.getPasswordHash())
                .addValue("role", user.getRole().name())
                .addValue("status", user.getStatus().name());
        User created = jdbc.queryForObject(sql, params, (rs, rowNum) -> {
            User mapped = new User();
            mapped.setId(rs.getLong("id"));
            mapped.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
            mapped.setUpdatedAt(rs.getObject("updated_at", java.time.OffsetDateTime.class));
            return mapped;
        });
        user.setId(created.getId());
        user.setCreatedAt(created.getCreatedAt());
        user.setUpdatedAt(created.getUpdatedAt());
        return user;
    }

    @Override
    public Optional<User> findById(Long id) {
        String sql = "SELECT id, username, email, password_hash, role, status, created_at, updated_at "
                + "FROM users WHERE id = :id";
        return queryForOptional(sql, new MapSqlParameterSource("id", id));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        String sql = "SELECT id, username, email, password_hash, role, status, created_at, updated_at "
                + "FROM users WHERE username = :username";
        return queryForOptional(sql, new MapSqlParameterSource("username", username));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        String sql = "SELECT id, username, email, password_hash, role, status, created_at, updated_at "
                + "FROM users WHERE email = :email";
        return queryForOptional(sql, new MapSqlParameterSource("email", email));
    }

    @Override
    public boolean existsByUsername(String username) {
        String sql = "SELECT COUNT(1) FROM users WHERE username = :username";
        return Long.valueOf(jdbc.queryForObject(sql, new MapSqlParameterSource("username", username), Long.class)) > 0;
    }

    @Override
    public boolean existsByEmail(String email) {
        String sql = "SELECT COUNT(1) FROM users WHERE email = :email";
        return Long.valueOf(jdbc.queryForObject(sql, new MapSqlParameterSource("email", email), Long.class)) > 0;
    }

    private Optional<User> queryForOptional(String sql, MapSqlParameterSource params) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, params, USER_ROW_MAPPER));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}