package hu.medicalappointment.booking.common.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@Testcontainers(disabledWithoutDocker = true)
class BackupRestoreIntegrationTest {
 @Container static PostgreSQLContainer<?> source = new PostgreSQLContainer<>("postgres:17");
 @Container static PostgreSQLContainer<?> restored = new PostgreSQLContainer<>("postgres:17");

 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", source::getJdbcUrl);
  registry.add("spring.datasource.username", source::getUsername);
  registry.add("spring.datasource.password", source::getPassword);
 }

 @Autowired JdbcTemplate jdbc;
 @MockitoBean OutboxPublisher outboxPublisher;
 @TempDir Path temp;

 @Test
 void restoresUsersProviderAndBothActiveAndCancelledBookings() throws Exception {
  UUID owner = UUID.randomUUID(), patient = UUID.randomUUID(), profile = UUID.randomUUID();
  UUID service = UUID.randomUUID(), slot = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE'),(?,?,'hash','PATIENT','ACTIVE')",
      owner, owner + "@example.test", patient, patient + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)", service, profile, service);
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()+interval '1 day',now()+interval '1 day 30 minutes','BOOKED')",
      slot, profile, service);
  for (String status : new String[] {"CANCELLED", "CONFIRMED"}) {
   jdbc.update("""
       INSERT INTO booking(id,patient_user_id,provider_profile_id,service_id,availability_slot_id,
         starts_at,ends_at,status,idempotency_key,payload_hash)
       SELECT ?,?,?,?,id,starts_at,ends_at,?,?,'hash' FROM availability_slot WHERE id=?
       """, UUID.randomUUID(), patient, profile, service, status, UUID.randomUUID(), slot);
  }
  jdbc.update("UPDATE booking SET cancelled_at=now() WHERE availability_slot_id=? AND status='CANCELLED'", slot);

  var dump = source.execInContainer("sh", "-c",
      "PGPASSWORD=\"$POSTGRES_PASSWORD\" pg_dump -h localhost -U \"$POSTGRES_USER\" -d \"$POSTGRES_DB\" -Fc -f /tmp/booking.dump");
  assertThat(dump.getExitCode()).as(dump.getStderr()).isZero();
  Path archive = temp.resolve("booking.dump");
  source.copyFileFromContainer("/tmp/booking.dump", archive.toString());
  restored.copyFileToContainer(MountableFile.forHostPath(archive), "/tmp/booking.dump");
  var restore = restored.execInContainer("sh", "-c",
      "PGPASSWORD=\"$POSTGRES_PASSWORD\" pg_restore -h localhost -U \"$POSTGRES_USER\" -d \"$POSTGRES_DB\" --no-owner --exit-on-error /tmp/booking.dump");
  assertThat(restore.getExitCode()).as(restore.getStderr()).isZero();

  try (var connection = DriverManager.getConnection(restored.getJdbcUrl(), restored.getUsername(), restored.getPassword());
       var statement = connection.prepareStatement("""
           SELECT b.status, b.cancelled_at FROM booking b
           JOIN app_user patient ON patient.id=b.patient_user_id
           JOIN provider_profile profile ON profile.id=b.provider_profile_id
           JOIN app_user owner ON owner.id=profile.owner_user_id
           JOIN service_offering service ON service.id=b.service_id AND service.provider_profile_id=profile.id
           JOIN availability_slot slot ON slot.id=b.availability_slot_id AND slot.provider_profile_id=profile.id
           WHERE patient.id=? AND owner.id=? AND profile.id=? AND slot.id=?
           """)) {
   statement.setObject(1, patient); statement.setObject(2, owner);
   statement.setObject(3, profile); statement.setObject(4, slot);
   try (var rows = statement.executeQuery()) {
    var statuses = new java.util.HashSet<String>();
    int count = 0;
    while (rows.next()) {
     String status = rows.getString(1);
     statuses.add(status);
     if ("CANCELLED".equals(status)) assertThat(rows.getTimestamp(2)).isNotNull();
     count++;
    }
    assertThat(count).isEqualTo(2);
    assertThat(statuses).containsExactlyInAnyOrder("CONFIRMED", "CANCELLED");
   }
  }
 }
}
