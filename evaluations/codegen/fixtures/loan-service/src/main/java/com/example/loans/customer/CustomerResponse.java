package com.example.loans.customer;

public record CustomerResponse(Long id, String name) {

    static CustomerResponse from(Customer customer) {
        return new CustomerResponse(customer.getId(), customer.getName());
    }
}
