package hu.medicalappointment.booking.notification.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.notification.application.NotificationInbox;
import hu.medicalappointment.booking.common.infrastructure.BookingEventMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@ConditionalOnProperty(name = "booking.notifications.enabled", havingValue = "true")
public class NotificationEventListener {
 private final NotificationInbox inbox;
 private final ObjectMapper json;

 public NotificationEventListener(NotificationInbox inbox, ObjectMapper json) {
  this.inbox = inbox;
  this.json = json;
 }

 @RabbitListener(queues = "booking.notifications")
 public void receive(Message message) throws IOException {
  var event = BookingEventMessage.parse(message, json);
  inbox.record(event.eventId(), event.bookingId(), event.eventType());
 }
}
