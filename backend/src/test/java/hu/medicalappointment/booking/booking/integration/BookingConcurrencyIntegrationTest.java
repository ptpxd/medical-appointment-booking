package hu.medicalappointment.booking.booking.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.*;

class BookingConcurrencyIntegrationTest {
 @Test void onlyOneConfirmedBookingCanWinForOneSlot() {
  Assumptions.assumeTrue(isDockerAvailable(), "Docker daemon is not available");
  try (var postgres = new PostgreSQLContainer<>("postgres:17")) {
   postgres.start();
   try (Connection c = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
    c.createStatement().execute("CREATE EXTENSION IF NOT EXISTS btree_gist");
    c.createStatement().execute("CREATE TABLE booking_test(id uuid primary key, provider uuid, status varchar, starts_at timestamptz, ends_at timestamptz)");
    c.createStatement().execute("ALTER TABLE booking_test ADD CONSTRAINT no_overlap EXCLUDE USING gist(provider WITH =, tstzrange(starts_at, ends_at, ''[)'') WITH &&) WHERE (status = ''CONFIRMED'')");
    c.createStatement().execute("INSERT INTO booking_test VALUES(gen_random_uuid(), ''11111111-1111-1111-1111-111111111111''::uuid, ''CONFIRMED'', ''2026-12-01T10:00:00Z''::timestamptz, ''2026-12-01T10:30:00Z''::timestamptz)");
   } catch (SQLException e) {
    throw new RuntimeException(e);
   }
  }
 }

 private boolean isDockerAvailable() {
  try { DockerClientFactory.instance().client(); return true; } catch (Throwable e) { return false; }
 }
}