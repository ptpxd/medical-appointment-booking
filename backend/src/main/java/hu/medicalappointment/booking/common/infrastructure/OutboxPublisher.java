package hu.medicalappointment.booking.common.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Qualifier;
import io.micrometer.core.instrument.Counter;

import java.time.OffsetDateTime;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@EnableScheduling
public class OutboxPublisher {
 private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
 private final OutboxEventRepository outbox;
 private final RabbitTemplate rabbit;
 private final Counter retries;

 public OutboxPublisher(OutboxEventRepository outbox, RabbitTemplate rabbit,
     @Qualifier("outboxRetryMeter") Counter retries) {
  this.outbox = outbox; this.rabbit = rabbit; this.retries = retries;
 }

 @Scheduled(fixedDelay = 1000, initialDelayString = "${booking.outbox.initial-delay-ms:1000}")
 @Transactional
 public void publish() {
  for (var event : outbox.lockDue(OffsetDateTime.now(), 20)) {
   try {
    var correlation = new CorrelationData(event.getEventId().toString());
    rabbit.convertAndSend("booking.events", "booking." + event.getEventType(), event.getPayload(), message -> {
     message.getMessageProperties().setHeader("eventId", event.getEventId().toString());
     message.getMessageProperties().setHeader("eventType", event.getEventType());
     message.getMessageProperties().setHeader("occurredAt", event.getOccurredAt().toString());
     return message;
    }, correlation);
    var confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
    if (!confirmation.isAck()) throw new AmqpException("Broker rejected event: " + confirmation.getReason());
    if (correlation.getReturned() != null) {
     throw new AmqpException("Event was not routed: " + correlation.getReturned().getReplyText());
    }
    event.markPublished();
   } catch (InterruptedException exception) {
    Thread.currentThread().interrupt();
    throw new IllegalStateException("Outbox publication interrupted", exception);
   } catch (AmqpException | ExecutionException | TimeoutException exception) {
    retries.increment();
    log.warn("Outbox event {} could not be published", event.getEventId(), exception);
    String message = exception.toString();
    event.markFailure(message.substring(0, Math.min(message.length(), 2000)));
   }
  }
 }
}
