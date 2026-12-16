package hu.medicalappointment.booking.booking.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers(disabledWithoutDocker = true)
class BookingLifecycleMigrationIntegrationTest {
 @Container
 static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

 private Flyway flyway;

 @BeforeEach
 void prepareVersionFive() throws SQLException {
  flyway = Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
      .target("6").cleanDisabled(false).load();
  flyway.clean();
  Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
      .target("5").load().migrate();
  try (var connection = connect(); var sql = connection.createStatement()) {
   sql.execute("""
       INSERT INTO app_user(id, email, password_hash, role, status) VALUES
         ('00000000-0000-0000-0000-000000000001', 'patient@example.test', 'hash', 'PATIENT', 'ACTIVE'),
         ('00000000-0000-0000-0000-000000000002', 'provider@example.test', 'hash', 'PROVIDER', 'ACTIVE')
       """);
   sql.execute("""
       INSERT INTO provider_profile(id, owner_user_id, status)
       VALUES ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000002', 'PUBLISHED')
       """);
   sql.execute("""
       INSERT INTO service_offering(id, provider_profile_id, name, duration_minutes, status)
       VALUES ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000003', 'Test', 30, 'ACTIVE')
       """);
  }
 }

 @Test
 void allowsHistoricalBookingsButRejectsTwoActiveBookingsAndOverlappingSlots() throws SQLException {
  try (var connection = connect(); var sql = connection.createStatement()) {
   sql.execute("""
       INSERT INTO availability_slot(id, provider_profile_id, service_id, starts_at, ends_at, status)
       VALUES ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000003',
               '00000000-0000-0000-0000-000000000004', '2030-01-01 10:00Z', '2030-01-01 10:30Z', 'BOOKED')
       """);
   sql.execute(bookingSql("00000000-0000-0000-0000-000000000006", "CANCELLED",
       "00000000-0000-0000-0000-000000000010"));
  }

  flyway.migrate();
  assertEquals("6", flyway.info().current().getVersion().getVersion());

  try (var connection = connect(); var sql = connection.createStatement()) {
   sql.execute(bookingSql("00000000-0000-0000-0000-000000000007", "CONFIRMED",
       "00000000-0000-0000-0000-000000000011"));
   assertThrows(SQLException.class, () -> sql.execute(bookingSql("00000000-0000-0000-0000-000000000008",
       "CONFIRMED", "00000000-0000-0000-0000-000000000012")));
   assertThrows(SQLException.class, () -> sql.execute("""
       INSERT INTO availability_slot(id, provider_profile_id, service_id, starts_at, ends_at, status)
       VALUES ('00000000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-000000000003',
               '00000000-0000-0000-0000-000000000004', '2030-01-01 10:15Z', '2030-01-01 10:45Z', 'OPEN')
       """));
   try (var rows = sql.executeQuery("SELECT count(*) FROM booking")) {
    rows.next();
    assertEquals(2, rows.getInt(1));
   }
  }
 }

 @Test
 void migrationRejectsExistingOverlapsWithoutDiscardingData() throws SQLException {
  try (var connection = connect(); var sql = connection.createStatement()) {
   sql.execute("""
       INSERT INTO availability_slot(id, provider_profile_id, service_id, starts_at, ends_at, status) VALUES
       ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000003',
        '00000000-0000-0000-0000-000000000004', '2030-01-01 10:00Z', '2030-01-01 10:30Z', 'BOOKED'),
       ('00000000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-000000000003',
        '00000000-0000-0000-0000-000000000004', '2030-01-01 10:15Z', '2030-01-01 10:45Z', 'OPEN')
       """);
  }
  assertThrows(FlywayException.class, () -> flyway.migrate());
  assertEquals("5", flyway.info().current().getVersion().getVersion());
  try (var connection = connect(); var sql = connection.createStatement();
       var rows = sql.executeQuery("SELECT count(*) FROM availability_slot")) {
   rows.next();
   assertEquals(2, rows.getInt(1));
  }
 }

 private Connection connect() throws SQLException {
  return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
 }

 private String bookingSql(String id, String status, String key) {
  return """
      INSERT INTO booking(id, patient_user_id, provider_profile_id, service_id, availability_slot_id,
                          starts_at, ends_at, status, idempotency_key, payload_hash)
      VALUES ('%s', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000003',
              '00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000005',
              '2030-01-01 10:00Z', '2030-01-01 10:30Z', '%s', '%s', 'hash')
      """.formatted(id, status, key);
 }
}
