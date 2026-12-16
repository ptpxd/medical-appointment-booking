package hu.medicalappointment.booking.identity.infrastructure;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.DriverManager;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers(disabledWithoutDocker = true)
class IdentityMigrationIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 Flyway flyway;

 @BeforeEach
 void prepare() {
  flyway = Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
      .cleanDisabled(false).load();
  flyway.clean();
  Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
      .target("6").load().migrate();
 }

 @Test
 void preservesAndNormalizesExistingAccount() throws SQLException {
  try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
       var sql = connection.createStatement()) {
   sql.execute("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (gen_random_uuid(),' Test@Example.Test ','hash','PATIENT','ACTIVE')");
   flyway.migrate();
   try (var result = sql.executeQuery("SELECT email FROM app_user")) {
    result.next();
    assertThat(result.getString(1)).isEqualTo("test@example.test");
   }
   assertThrows(SQLException.class, () -> sql.execute(
       "INSERT INTO app_user(id,email,password_hash,role,status) VALUES (gen_random_uuid(),'TEST@example.test','hash','PATIENT','ACTIVE')"));
  }
 }

 @Test
 void collisionStopsMigrationWithoutChangingAccounts() throws SQLException {
  try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
       var sql = connection.createStatement()) {
   sql.execute("INSERT INTO app_user(id,email,password_hash,role,status) VALUES "
       + "(gen_random_uuid(),'Test@example.test','hash','PATIENT','ACTIVE'),"
       + "(gen_random_uuid(),'test@example.test','hash','PATIENT','ACTIVE')");
   assertThrows(FlywayException.class, () -> flyway.migrate());
   try (var result = sql.executeQuery("SELECT count(*) FROM app_user")) {
    result.next();
    assertThat(result.getInt(1)).isEqualTo(2);
   }
   assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("6");
  }
 }
}
