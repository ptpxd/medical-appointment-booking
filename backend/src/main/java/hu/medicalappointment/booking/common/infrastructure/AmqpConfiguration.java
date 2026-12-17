package hu.medicalappointment.booking.common.infrastructure;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AmqpConfiguration {
 @Bean RabbitTemplateCustomizer mandatoryOutboxRouting() { return template -> template.setMandatory(true); }
 @Bean TopicExchange bookingExchange() { return new TopicExchange("booking.events"); }
 @Bean Queue bookingQueue() { return QueueBuilder.durable("booking.events").withArgument("x-dead-letter-exchange", "booking.dlx").build(); }
 @Bean Binding bookingBinding(Queue bookingQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(bookingQueue).to(bookingExchange).with("booking.#");
 }
 @Bean Queue notificationQueue() {
  return QueueBuilder.durable("booking.notifications").withArgument("x-dead-letter-exchange", "booking.dlx").build();
 }
 @Bean Binding notificationConfirmedBinding(Queue notificationQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(notificationQueue).to(bookingExchange).with("booking.BookingConfirmed");
 }
 @Bean Binding notificationCancelledBinding(Queue notificationQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(notificationQueue).to(bookingExchange).with("booking.BookingCancelled");
 }
 @Bean Binding notificationRescheduledBinding(Queue notificationQueue, TopicExchange bookingExchange) {
  return BindingBuilder.bind(notificationQueue).to(bookingExchange).with("booking.BookingRescheduled");
 }
 @Bean TopicExchange deadLetterExchange() { return new TopicExchange("booking.dlx"); }
 @Bean Queue deadLetterQueue() { return QueueBuilder.durable("booking.events.dlq").build(); }
 @Bean Binding deadLetterBinding(Queue deadLetterQueue, TopicExchange deadLetterExchange) {
  return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with("#");
 }
}
