package com.kbank.service;

import com.kbank.dto.CustomerResponse;
import com.kbank.dto.UpdateCustomerRequest;
import com.kbank.exception.ResourceNotFoundException;
import com.kbank.model.Customer;
import com.kbank.repository.CustomerRepository;
import com.kbank.security.SecurityUserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerProfile(SecurityUserDetails principal) {
        return CustomerResponse.from(loadCustomer(principal));
    }

    @Transactional
    public CustomerResponse updateCustomerProfile(SecurityUserDetails principal, UpdateCustomerRequest request) {
        Customer customer = loadCustomer(principal);
        customer.setFirstName(request.getFirstName());
        customer.setMiddleName(request.getMiddleName());
        customer.setLastName(request.getLastName());
        customer.setPhone(request.getPhone());
        customer.setAddress(request.getAddress());
        customerRepository.updateProfile(customer);
        return CustomerResponse.from(customer);
    }

    private Customer loadCustomer(SecurityUserDetails principal) {
        return customerRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
    }
}