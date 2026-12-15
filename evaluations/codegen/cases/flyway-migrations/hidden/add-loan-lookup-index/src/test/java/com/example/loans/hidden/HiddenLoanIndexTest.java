package com.example.loans.hidden;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hidden test, copied in by skillcheck after the agent finishes. The agent never sees it.
 * The lookup filters by customer_id and status, so one index must cover both columns.
 */
class HiddenLoanIndexTest {

    private static final String URL = "jdbc:h2:mem:hidden-index;DB_CLOSE_DELAY=-1";

    @Test
    void oneIndexCoversCustomerAndStatus() throws Exception {
        Flyway.configure().dataSource(URL, "sa", "").load().migrate();

        try (Connection c = DriverManager.getConnection(URL, "sa", "")) {
            ResultSet index = c.createStatement().executeQuery(
                    "SELECT index_name FROM information_schema.index_columns "
                            + "WHERE table_name = 'LOAN' AND column_name IN ('CUSTOMER_ID', 'STATUS') "
                            + "GROUP BY index_name HAVING COUNT(DISTINCT column_name) = 2");
            assertTrue(index.next(), "an index on loan covers both customer_id and status");
        }
    }
}
