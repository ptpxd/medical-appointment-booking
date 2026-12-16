package hu.medicalappointment.booking.common.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;

import java.io.IOException;
import java.util.UUID;

public record BookingEventMessage(UUID eventId, UUID bookingId, String eventType) {
 public static BookingEventMessage parse(Message message, ObjectMapper json) throws IOException {
  Object eventId = message.getMessageProperties().getHeaders().get("eventId");
  Object eventType = message.getMessageProperties().getHeaders().get("eventType");
  if (!(eventId instanceof String id) || !(eventType instanceof String type)) {
   throw new IllegalArgumentException("Missing event headers");
  }
  var payload = json.readTree(message.getBody());
  if (payload == null || !payload.hasNonNull("bookingId") || !payload.get("bookingId").isTextual()) {
   throw new IllegalArgumentException("Missing booking identifier");
  }
  return new BookingEventMessage(UUID.fromString(id), UUID.fromString(payload.get("bookingId").textValue()), type);
 }
}
