package hu.medicalappointment.booking.common.infrastructure;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.beans.factory.ObjectProvider;

@Configuration
public class ObservabilityConfiguration {
 @Bean Counter bookingConflictMeter(MeterRegistry registry) { return registry.counter("booking.conflict"); }
 @Bean Counter outboxRetryMeter(MeterRegistry registry) { return registry.counter("outbox.retry"); }
 @Bean Counter notificationFailureMeter(MeterRegistry registry) { return registry.counter("notification.failure"); }

 @Bean
 MeterBinder backlogMeters(JdbcTemplate jdbc) {
  return registry -> {
   Gauge.builder("outbox.backlog", jdbc,
       db -> db.queryForObject("SELECT count(*) FROM outbox_event WHERE published_at IS NULL", Long.class)).register(registry);
   Gauge.builder("notification.backlog", jdbc,
       db -> db.queryForObject("SELECT count(*) FROM notification WHERE status='PENDING'", Long.class)).register(registry);
   Gauge.builder("password.reset.backlog", jdbc,
       db -> db.queryForObject("SELECT count(*) FROM password_reset_delivery WHERE status='PENDING'", Long.class)).register(registry);
  };
 }

 @Bean
 MeterBinder brokerQueueMeters(ObjectProvider<AmqpAdmin> admins) {
  return registry -> {
   AmqpAdmin admin = admins.getIfAvailable();
   if (admin == null) return;
   for (String queue : new String[]{"booking.events", "booking.notifications", "booking.events.dlq"}) {
    Gauge.builder("broker.queue.ready", admin, broker -> {
     var info = broker.getQueueInfo(queue);
     return info == null ? Double.NaN : info.getMessageCount();
    }).tag("queue", queue).register(registry);
   }
  };
 }
}
