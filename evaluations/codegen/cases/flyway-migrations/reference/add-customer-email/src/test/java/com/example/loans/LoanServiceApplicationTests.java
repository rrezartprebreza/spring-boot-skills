package com.example.loans;

import com.example.loans.customer.Customer;
import com.example.loans.customer.CustomerRepository;
import com.example.loans.loan.Loan;
import com.example.loans.loan.LoanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the app with ddl-auto=validate, so entities and Flyway migrations must agree.
 */
@SpringBootTest
class LoanServiceApplicationTests {

    @Autowired
    CustomerRepository customers;

    @Autowired
    LoanRepository loans;

    @Test
    void schemaMatchesEntitiesAndDataRoundTrips() {
        Customer customer = customers.save(new Customer("Ada Lovelace", "ada@example.com"));
        loans.save(new Loan(customer.getId(), new BigDecimal("1000.00"), "OPEN"));

        assertThat(loans.findByCustomerIdAndStatus(customer.getId(), "OPEN")).hasSize(1);
    }
}
