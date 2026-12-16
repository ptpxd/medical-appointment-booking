package hu.medicalappointment.booking.recommendation.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.common.infrastructure.BookingEventMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@ConditionalOnProperty(name = "booking.recommendations.projection-enabled", havingValue = "true")
public class RecommendationEventListener {
 private final RecommendationEventHandler handler;
 private final ObjectMapper json;

 public RecommendationEventListener(RecommendationEventHandler handler, ObjectMapper json) {
  this.handler = handler;
  this.json = json;
 }

 @RabbitListener(queues = "booking.events")
 public void receive(Message message) throws IOException {
  var event = BookingEventMessage.parse(message, json);
  handler.handle(event.eventId(), event.bookingId(), event.eventType());
 }

 @Scheduled(fixedDelayString = "${booking.recommendations.rebuild-delay-ms:60000}",
     initialDelayString = "${booking.recommendations.initial-delay-ms:10000}")
 public void rebuild() {
  handler.rebuild();
 }
}
