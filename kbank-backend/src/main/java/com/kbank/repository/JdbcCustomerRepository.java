package com.kbank.repository;

import com.kbank.model.Customer;
import com.kbank.model.CustomerAdminView;
import com.kbank.model.UserStatus;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcCustomerRepository implements CustomerRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCustomerRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Customer> CUSTOMER_ROW_MAPPER = (rs, rowNum) -> {
        Customer customer = new Customer();
        customer.setId(rs.getLong("id"));
        customer.setUserId(rs.getLong("user_id"));
        customer.setFirstName(rs.getString("first_name"));
        customer.setMiddleName(rs.getString("middle_name"));
        customer.setLastName(rs.getString("last_name"));
        customer.setPhone(rs.getString("phone"));
        customer.setAddress(rs.getString("address"));
        customer.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
        customer.setUpdatedAt(rs.getObject("updated_at", java.time.OffsetDateTime.class));
        return customer;
    };

    @Override
    public Customer save(Customer customer) {
        String sql = """
                INSERT INTO customers (user_id, first_name, middle_name, last_name, phone, address)
                VALUES (:userId, :firstName, :middleName, :lastName, :phone, :address)
                RETURNING id, created_at, updated_at
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", customer.getUserId())
                .addValue("firstName", customer.getFirstName())
                .addValue("middleName", customer.getMiddleName())
                .addValue("lastName", customer.getLastName())
                .addValue("phone", customer.getPhone())
                .addValue("address", customer.getAddress());
        Customer created = jdbc.queryForObject(sql, params, (rs, rowNum) -> {
            Customer mapped = new Customer();
            mapped.setId(rs.getLong("id"));
            mapped.setCreatedAt(rs.getObject("created_at", java.time.OffsetDateTime.class));
            mapped.setUpdatedAt(rs.getObject("updated_at", java.time.OffsetDateTime.class));
            return mapped;
        });
        customer.setId(created.getId());
        customer.setCreatedAt(created.getCreatedAt());
        customer.setUpdatedAt(created.getUpdatedAt());
        return customer;
    }

    @Override
    public Optional<Customer> findById(Long id) {
        String sql = "SELECT id, user_id, first_name, middle_name, last_name, phone, address, created_at, updated_at "
                + "FROM customers WHERE id = :id";
        return queryForOptional(sql, new MapSqlParameterSource("id", id));
    }

    @Override
    public Optional<Customer> findByUserId(Long userId) {
        String sql = "SELECT id, user_id, first_name, middle_name, last_name, phone, address, created_at, updated_at "
                + "FROM customers WHERE user_id = :userId";
        return queryForOptional(sql, new MapSqlParameterSource("userId", userId));
    }

    @Override
    public boolean updateProfile(Customer customer) {
        String sql = """
                UPDATE customers
                SET first_name = :firstName,
                    middle_name = :middleName,
                    last_name = :lastName,
                    phone = :phone,
                    address = :address,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", customer.getId())
                .addValue("firstName", customer.getFirstName())
                .addValue("middleName", customer.getMiddleName())
                .addValue("lastName", customer.getLastName())
                .addValue("phone", customer.getPhone())
                .addValue("address", customer.getAddress());
        return jdbc.update(sql, params) > 0;
    }

    @Override
    public List<CustomerAdminView> findAllWithUser() {
        String sql = """
                SELECT c.id, c.user_id, u.username, u.email,
                       c.first_name, c.middle_name, c.last_name,
                       c.phone, c.address, u.status,
                       c.created_at, c.updated_at
                FROM customers c
                JOIN users u ON u.id = c.user_id
                ORDER BY c.id ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource(), (rs, rowNum) -> new CustomerAdminView(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("first_name"),
                rs.getString("middle_name"),
                rs.getString("last_name"),
                rs.getString("phone"),
                rs.getString("address"),
                UserStatus.valueOf(rs.getString("status")),
                rs.getObject("created_at", java.time.OffsetDateTime.class),
                rs.getObject("updated_at", java.time.OffsetDateTime.class)));
    }

    private Optional<Customer> queryForOptional(String sql, MapSqlParameterSource params) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, params, CUSTOMER_ROW_MAPPER));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}