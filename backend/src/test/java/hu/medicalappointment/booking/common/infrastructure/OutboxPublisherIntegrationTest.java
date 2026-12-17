package hu.medicalappointment.booking.common.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import io.micrometer.core.instrument.MeterRegistry;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

// A sorok és kötések csak a bekapcsolt fogyasztóhoz jönnek létre (spec 012), ezért mindkettő be van kapcsolva;
// a figyelők viszont nem indulnak el, hogy a teszt maga olvashassa ki az üzenetet a sorból.
@SpringBootTest(properties = {"booking.outbox.initial-delay-ms=60000", "booking.recommendations.events-enabled=true",
    "booking.notifications.enabled=true", "spring.rabbitmq.listener.simple.auto-startup=false"})
@Testcontainers(disabledWithoutDocker = true)
class OutboxPublisherIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @Container static GenericContainer<?> rabbit = new GenericContainer<>("rabbitmq:4-management")
     .withEnv("RABBITMQ_DEFAULT_USER", "bookingtest")
     .withEnv("RABBITMQ_DEFAULT_PASS", "bookingtest")
     .withExposedPorts(5672);

 @DynamicPropertySource
 static void properties(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
  registry.add("spring.rabbitmq.host", rabbit::getHost);
  registry.add("spring.rabbitmq.port", () -> rabbit.getMappedPort(5672));
  registry.add("spring.rabbitmq.username", () -> "bookingtest");
  registry.add("spring.rabbitmq.password", () -> "bookingtest");
 }

 @Autowired OutboxPublisher publisher;
 @Autowired OutboxEventRepository outbox;
 @Autowired JdbcTemplate jdbc;
 @Autowired RabbitTemplate template;
 @Autowired AmqpAdmin admin;
 @Autowired MeterRegistry meters;
 @Autowired @Qualifier("bookingBinding") Binding binding;
 @Autowired @Qualifier("notificationConfirmedBinding") Binding notificationConfirmedBinding;
 @Autowired @Qualifier("notificationCancelledBinding") Binding notificationCancelledBinding;

 @Test
 void unroutableEventIsRetriedOnlyWhenDueThenMarkedPublishedAfterConfirmation() {
  double retries = meters.get("outbox.retry").counter().count();
  UUID eventId = UUID.randomUUID();
  outbox.saveAndFlush(new OutboxEventEntity(eventId, "Booking", UUID.randomUUID().toString(),
      "BookingConfirmed", "{\"value\":\"test\"}"));
  assertThat(meters.get("outbox.backlog").gauge().value()).isGreaterThanOrEqualTo(1);
  admin.removeBinding(binding);
  admin.removeBinding(notificationConfirmedBinding);
  admin.removeBinding(notificationCancelledBinding);
  try {
   publisher.publish();
   assertThat(jdbc.queryForObject("SELECT published_at IS NULL FROM outbox_event WHERE event_id=?", Boolean.class, eventId)).isTrue();
   assertThat(jdbc.queryForObject("SELECT attempt_count FROM outbox_event WHERE event_id=?", Integer.class, eventId)).isEqualTo(1);
   assertThat(meters.get("outbox.retry").counter().count()).isEqualTo(retries + 1);
   publisher.publish();
   assertThat(jdbc.queryForObject("SELECT attempt_count FROM outbox_event WHERE event_id=?", Integer.class, eventId)).isEqualTo(1);
  } finally {
   admin.declareBinding(binding);
   admin.declareBinding(notificationConfirmedBinding);
   admin.declareBinding(notificationCancelledBinding);
  }
  jdbc.update("UPDATE outbox_event SET next_attempt_at=now() - interval '1 minute' WHERE event_id=?", eventId);
  publisher.publish();
  assertThat(jdbc.queryForObject("SELECT published_at IS NOT NULL FROM outbox_event WHERE event_id=?", Boolean.class, eventId)).isTrue();
  assertThat(meters.get("broker.queue.ready").tag("queue", "booking.events").gauge().value()).isGreaterThanOrEqualTo(1);
  var message = template.receive("booking.events", 3000);
  assertThat(message).isNotNull();
  assertThat(message.getMessageProperties().getHeaders().get("eventId")).isEqualTo(eventId.toString());
  assertThat(message.getMessageProperties().getHeaders().get("eventType")).isEqualTo("BookingConfirmed");
  assertThat(message.getMessageProperties().getHeaders().get("occurredAt")).isNotNull();
 }

 @Test
 void competingPublishersDoNotPublishTheSameLockedEventTwice() throws Exception {
  UUID eventId = UUID.randomUUID();
  outbox.saveAndFlush(new OutboxEventEntity(eventId, "Booking", UUID.randomUUID().toString(),
      "BookingConfirmed", "{\"value\":\"test\"}"));
  var gate = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(2)) {
   var results = IntStream.range(0, 2).mapToObj(index -> executor.submit(() -> {
    gate.await();
    publisher.publish();
    return null;
   })).toList();
   gate.countDown();
   for (var result : results) result.get(30, TimeUnit.SECONDS);
  }
  var message = template.receive("booking.events", 3000);
  assertThat(message).isNotNull();
  assertThat(message.getMessageProperties().getHeaders().get("eventId")).isEqualTo(eventId.toString());
  assertThat(template.receive("booking.events", 300)).isNull();
  assertThat(jdbc.queryForObject("SELECT published_at IS NOT NULL FROM outbox_event WHERE event_id=?", Boolean.class, eventId)).isTrue();
 }
}
