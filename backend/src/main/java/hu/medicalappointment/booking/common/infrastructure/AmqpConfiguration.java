package hu.medicalappointment.booking.common.infrastructure;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Üzenetsorok a foglalási eseményekhez. Egy sor csak akkor jön létre (és kap kötést), ha a fogyasztója be van
 * kapcsolva, így alapbeállítással sem halmozódnak fel olvasatlan üzenetek. Az outbox kötelező kézbesítéssel küld:
 * ha egy eseménynek egyetlen sor sem fogadója, a küldés hibaként naplózódik és újrapróbálódik, ezért legalább az
 * ajánlási fogyasztó (booking.recommendations.events-enabled, alapból bekapcsolva) fusson.
 */
@Configuration
public class AmqpConfiguration {
 @Bean RabbitTemplateCustomizer mandatoryOutboxRouting() { return template -> template.setMandatory(true); }
 @Bean TopicExchange bookingExchange() { return new TopicExchange("booking.events"); }
 @Bean @ConditionalOnProperty(name = "booking.recommendations.events-enabled", havingValue = "true")
 Queue bookingQueue() { return QueueBuilder.durable("booking.events").withArgument("x-dead-letter-exchange", "booking.dlx").build(); }
 @Bean @ConditionalOnProperty(name = "booking.recommendations.events-enabled", havingValue = "true")
 Binding bookingBinding(Queue bookingQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(bookingQueue).to(bookingExchange).with("booking.#");
 }
 @Bean @ConditionalOnProperty(name = "booking.notifications.enabled", havingValue = "true")
 Queue notificationQueue() {
  return QueueBuilder.durable("booking.notifications").withArgument("x-dead-letter-exchange", "booking.dlx").build();
 }
 @Bean @ConditionalOnProperty(name = "booking.notifications.enabled", havingValue = "true")
 Binding notificationConfirmedBinding(Queue notificationQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(notificationQueue).to(bookingExchange).with("booking.BookingConfirmed");
 }
 @Bean @ConditionalOnProperty(name = "booking.notifications.enabled", havingValue = "true")
 Binding notificationCancelledBinding(Queue notificationQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(notificationQueue).to(bookingExchange).with("booking.BookingCancelled");
 }
 @Bean @ConditionalOnProperty(name = "booking.notifications.enabled", havingValue = "true")
 Binding notificationRescheduledBinding(Queue notificationQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(notificationQueue).to(bookingExchange).with("booking.BookingRescheduled");
 }
 @Bean TopicExchange deadLetterExchange() { return new TopicExchange("booking.dlx"); }
 @Bean Queue deadLetterQueue() { return QueueBuilder.durable("booking.events.dlq").build(); }
 @Bean Binding deadLetterBinding(Queue deadLetterQueue, TopicExchange deadLetterExchange) {
  return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with("#");
 }
}
