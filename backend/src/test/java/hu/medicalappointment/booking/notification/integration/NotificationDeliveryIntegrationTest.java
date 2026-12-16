package hu.medicalappointment.booking.notification.integration;

import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.infrastructure.NotificationDispatcher;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationEventHandler;
import jakarta.mail.MessagingException;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import io.micrometer.core.instrument.MeterRegistry;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
    "booking.notifications.enabled=true",
    "booking.recommendations.projection-enabled=true",
    "booking.recommendations.initial-delay-ms=60000",
    "booking.notifications.initial-delay-ms=60000",
    "booking.outbox.initial-delay-ms=60000"
})
@Testcontainers(disabledWithoutDocker = true)
class NotificationDeliveryIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @Container static GenericContainer<?> rabbit = new GenericContainer<>("rabbitmq:4-management")
     .withEnv("RABBITMQ_DEFAULT_USER", "bookingtest").withEnv("RABBITMQ_DEFAULT_PASS", "bookingtest").withExposedPorts(5672);
 @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
  registry.add("spring.rabbitmq.host", rabbit::getHost);
  registry.add("spring.rabbitmq.port", () -> rabbit.getMappedPort(5672));
  registry.add("spring.rabbitmq.username", () -> "bookingtest");
  registry.add("spring.rabbitmq.password", () -> "bookingtest");
 }

 @Autowired JdbcTemplate jdbc;
 @Autowired CreateBookingService bookingService;
 @Autowired CancelProviderBookingService cancellations;
 @Autowired OutboxPublisher publisher;
 @Autowired RabbitTemplate rabbitTemplate;
 @Autowired NotificationDispatcher dispatcher;
 @Autowired MeterRegistry meters;
 @Autowired RecommendationEventHandler recommendation;
 @MockitoBean SmtpMailSender sender;

 @Test
 void brokerRedeliveryIsDeduplicatedAndFailedEmailsAreRetried() throws Exception {
  UUID owner = UUID.randomUUID(), patient = UUID.randomUUID(), profile = UUID.randomUUID();
  UUID service = UUID.randomUUID(), slot = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE'),(?,?,'hash','PATIENT','ACTIVE')",
      owner, owner + "@example.test", patient, patient + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)",
      service, profile, service);
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) "
      + "VALUES (?,?,?,now()+interval '1 day',now()+interval '1 day 30 minutes','OPEN')", slot, profile, service);
  var booking = bookingService.create(patient, slot, UUID.randomUUID());
  UUID eventId = jdbc.queryForObject("SELECT event_id FROM outbox_event WHERE aggregate_id=?", UUID.class, booking.getId().toString());
  publisher.publish();
  await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
      assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=?", Integer.class, eventId)).isEqualTo(2));
  await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
      assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE consumer_name='recommendation' AND event_id=?", Integer.class, eventId)).isEqualTo(1));
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_slot WHERE id=?", Integer.class, slot)).isZero();
  rabbitTemplate.convertAndSend("booking.events", "booking.BookingConfirmed",
      "{\"bookingId\":\"" + booking.getId() + "\"}", message -> {
       message.getMessageProperties().setHeader("eventId", eventId.toString());
       message.getMessageProperties().setHeader("eventType", "BookingConfirmed");
       return message;
      });
  await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
      assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE consumer_name='notification' AND event_id=?", Integer.class, eventId)).isEqualTo(1));
  doThrow(new MessagingException("test failure")).when(sender).send(any(), anyString(), anyString(), anyString());
  double failuresBefore = meters.get("notification.failure").counter().count();
  assertThat(meters.get("notification.backlog").gauge().value()).isGreaterThanOrEqualTo(2);
  dispatcher.dispatch();
  assertThat(meters.get("notification.failure").counter().count()).isEqualTo(failuresBefore + 2);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=? AND status='PENDING' AND attempt_count=1", Integer.class, eventId)).isEqualTo(2);
  dispatcher.dispatch();
  verify(sender, times(2)).send(any(), anyString(), anyString(), anyString());
  jdbc.update("UPDATE notification SET next_attempt_at=now()-interval '1 minute' WHERE event_id=?", eventId);
  reset(sender);
  dispatcher.dispatch();
  dispatcher.dispatch();
  verify(sender, times(2)).send(any(), anyString(), anyString(), anyString());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=? AND status='SENT' AND accepted_at IS NOT NULL", Integer.class, eventId)).isEqualTo(2);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=?", Integer.class, eventId)).isEqualTo(2);

  cancellations.cancelForPatient(patient, booking.getId());
  UUID cancelledEvent = jdbc.queryForObject("SELECT event_id FROM outbox_event WHERE aggregate_id=? AND event_type='BookingCancelled'",
      UUID.class, booking.getId().toString());
  publisher.publish();
  await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
      assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=?", Integer.class, cancelledEvent)).isEqualTo(2));
  await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
      assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_slot WHERE id=?", Integer.class, slot)).isEqualTo(1));
  recommendation.handle(UUID.randomUUID(), booking.getId(), "BookingConfirmed");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_slot WHERE id=?", Integer.class, slot)).isEqualTo(1);
  recommendation.rebuild();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_slot WHERE id=?", Integer.class, slot)).isEqualTo(1);
  jdbc.update("UPDATE provider_profile SET status='SUSPENDED' WHERE id=?", profile);
  recommendation.rebuild();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_projection WHERE provider_profile_id=?", Integer.class, profile)).isZero();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_slot WHERE id=?", Integer.class, slot)).isZero();
  dispatcher.dispatch();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=? AND status='SENT'", Integer.class, cancelledEvent)).isEqualTo(2);

  UUID invalidEvent = UUID.randomUUID();
  rabbitTemplate.convertAndSend("booking.events", "booking.BookingConfirmed",
      "{\"bookingId\":\"" + UUID.randomUUID() + "\"}", message -> {
       message.getMessageProperties().setHeader("eventId", invalidEvent.toString());
       message.getMessageProperties().setHeader("eventType", "BookingConfirmed");
       return message;
      });
  var deadLetter = rabbitTemplate.receive("booking.events.dlq", 15000);
  assertThat(deadLetter).isNotNull();
  assertThat(deadLetter.getMessageProperties().getHeaders().get("eventId")).isEqualTo(invalidEvent.toString());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE consumer_name='notification' AND event_id=?", Integer.class, invalidEvent)).isZero();
 }
}
