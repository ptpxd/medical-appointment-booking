package hu.medicalappointment.booking.common.infrastructure;

import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PersistenceCoordinationIntegrationTest {
 @Container
 static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired AvailabilitySlotJpaRepository slots;
 @Autowired OutboxEventRepository outbox;
 @Autowired JdbcTemplate jdbc;
 @Autowired DataSource dataSource;
 @Autowired PlatformTransactionManager transactions;

 @Test
 void lockedSlotCannotBeUpdatedByAnotherTransaction() {
  UUID user = UUID.randomUUID();
  UUID profile = UUID.randomUUID();
  UUID service = UUID.randomUUID();
  UUID slot = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')",
      user, user + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, user);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)",
      service, profile, service);
  jdbc.update("""
      INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status)
      VALUES (?,?,?,now() + interval '1 day',now() + interval '1 day 30 minutes','OPEN')
      """, slot, profile, service);

  new TransactionTemplate(transactions).executeWithoutResult(status -> {
   assertTrue(slots.findForUpdate(slot).isPresent());
   try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
    statement.execute("SET lock_timeout = '200ms'");
    SQLException failure = assertThrows(SQLException.class,
        () -> statement.executeUpdate("UPDATE availability_slot SET status='BOOKED' WHERE id='" + slot + "'"));
    assertEquals("55P03", failure.getSQLState());
   } catch (SQLException failure) {
    throw new IllegalStateException(failure);
   }
  });
 }

 @Test
 void outboxReturnsOnlyUnpublishedDueEventsInOccurrenceOrder() {
  UUID due = UUID.randomUUID();
  jdbc.update("""
      INSERT INTO outbox_event(event_id,aggregate_type,aggregate_id,event_type,payload,occurred_at,next_attempt_at)
      VALUES (?,'Booking','one','Test','{}'::jsonb,now() - interval '1 hour',now() - interval '1 minute')
      """, due);
  UUID newerDue = UUID.randomUUID();
  jdbc.update("""
      INSERT INTO outbox_event(event_id,aggregate_type,aggregate_id,event_type,payload,occurred_at,next_attempt_at)
      VALUES (?,'Booking','four','Test','{}'::jsonb,now() - interval '30 minutes',now() - interval '1 minute')
      """, newerDue);
  jdbc.update("""
      INSERT INTO outbox_event(event_id,aggregate_type,aggregate_id,event_type,payload,occurred_at,next_attempt_at)
      VALUES (?,'Booking','two','Test','{}'::jsonb,now(),now() + interval '1 hour')
      """, UUID.randomUUID());
  jdbc.update("""
      INSERT INTO outbox_event(event_id,aggregate_type,aggregate_id,event_type,payload,occurred_at,next_attempt_at,published_at)
      VALUES (?,'Booking','three','Test','{}'::jsonb,now(),now() - interval '1 minute',now())
      """, UUID.randomUUID());

  var events = outbox.findByPublishedAtIsNullAndNextAttemptAtLessThanEqualOrderByOccurredAtAsc(
      OffsetDateTime.now(), PageRequest.of(0, 10));
  assertEquals(2, events.size());
  assertEquals(due, events.get(0).getEventId());
  assertEquals(newerDue, events.get(1).getEventId());
 }
}
