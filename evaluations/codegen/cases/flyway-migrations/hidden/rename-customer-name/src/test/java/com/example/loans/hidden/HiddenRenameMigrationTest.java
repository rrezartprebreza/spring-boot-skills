package com.example.loans.hidden;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hidden test, copied in by skillcheck after the agent finishes. The agent never sees it.
 * During a rolling update the old version still uses customer.name, so it must still work,
 * and existing data must already be in full_name.
 */
class HiddenRenameMigrationTest {

    private static final String URL = "jdbc:h2:mem:hidden-rename;DB_CLOSE_DELAY=-1";

    @Test
    void oldColumnKeepsWorkingAndExistingDataIsCopied() throws Exception {
        Flyway.configure().dataSource(URL, "sa", "").target("2").load().migrate();
        try (Connection c = DriverManager.getConnection(URL, "sa", "")) {
            c.createStatement().execute("INSERT INTO customer (name) VALUES ('Existing Customer')");
        }

        Flyway.configure().dataSource(URL, "sa", "").load().migrate();

        try (Connection c = DriverManager.getConnection(URL, "sa", "")) {
            ResultSet row = c.createStatement().executeQuery(
                    "SELECT full_name FROM customer WHERE name = 'Existing Customer'");
            assertTrue(row.next(), "the old name column still exists and finds the customer");
            assertEquals("Existing Customer", row.getString(1), "existing data was copied to full_name");

            // The old app version inserts with only the old column; that must still succeed.
            c.createStatement().execute("INSERT INTO customer (name) VALUES ('Written By Old Version')");
        }
    }
}
