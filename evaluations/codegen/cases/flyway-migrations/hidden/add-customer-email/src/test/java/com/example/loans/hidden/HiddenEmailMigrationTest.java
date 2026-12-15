package com.example.loans.hidden;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hidden test, copied in by skillcheck after the agent finishes. The agent never sees it.
 * A customer that existed before the change must survive the new migrations with an email,
 * and the email column must be required.
 */
class HiddenEmailMigrationTest {

    private static final String URL = "jdbc:h2:mem:hidden-email;DB_CLOSE_DELAY=-1";

    @Test
    void existingCustomersKeepWorkingAndEmailIsRequired() throws Exception {
        Flyway.configure().dataSource(URL, "sa", "").target("2").load().migrate();
        try (Connection c = DriverManager.getConnection(URL, "sa", "")) {
            c.createStatement().execute("INSERT INTO customer (name) VALUES ('Existing Customer')");
        }

        Flyway.configure().dataSource(URL, "sa", "").load().migrate();

        try (Connection c = DriverManager.getConnection(URL, "sa", "")) {
            ResultSet row = c.createStatement().executeQuery(
                    "SELECT email FROM customer WHERE name = 'Existing Customer'");
            assertTrue(row.next(), "the existing customer is still there");
            assertNotNull(row.getString(1), "the existing customer has an email after the migration");

            ResultSet column = c.createStatement().executeQuery(
                    "SELECT is_nullable FROM information_schema.columns "
                            + "WHERE table_name = 'CUSTOMER' AND column_name = 'EMAIL'");
            assertTrue(column.next(), "customer.email exists");
            assertEquals("NO", column.getString(1), "customer.email is required (NOT NULL)");
        }
    }
}
