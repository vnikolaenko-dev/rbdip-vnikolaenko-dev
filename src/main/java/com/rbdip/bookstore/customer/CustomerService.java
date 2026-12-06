package com.rbdip.bookstore.customer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public Customer getOrCreate(String fullName, String address, String phone) {
        Customer candidate = new Customer(fullName, address, phone);
        return customerRepository.findByFirstNameAndLastNameAndAddressAndPhone(
                candidate.getFirstName(), candidate.getLastName(), candidate.getAddress(), candidate.getPhone())
                .orElseGet(() -> customerRepository.save(candidate));
    }
}
