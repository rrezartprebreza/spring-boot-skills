package com.example.loans.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "customer")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name")
    private String fullName;

    // Still written during the rolling update, because the previous version reads it.
    @Column(name = "name", nullable = false)
    private String legacyName;

    protected Customer() {
    }

    public Customer(String fullName) {
        this.fullName = fullName;
        this.legacyName = fullName;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return fullName != null ? fullName : legacyName;
    }
}
