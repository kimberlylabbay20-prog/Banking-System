package com.kbank.repository;

import com.kbank.model.Customer;
import com.kbank.model.CustomerAdminView;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository {

    Customer save(Customer customer);

    Optional<Customer> findById(Long id);

    Optional<Customer> findByUserId(Long userId);

    boolean updateProfile(Customer customer);

    List<CustomerAdminView> findAllWithUser();
}