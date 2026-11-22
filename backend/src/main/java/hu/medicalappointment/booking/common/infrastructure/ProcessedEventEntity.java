package hu.medicalappointment.booking.common.infrastructure;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;
@Entity @Table(name="processed_event",uniqueConstraints=@UniqueConstraint(columnNames={"consumer_name","event_id"}))
public class ProcessedEventEntity {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="consumer_name") private String consumerName;
 @Column(name="event_id") private UUID eventId;
 @Column(name="processed_at") private OffsetDateTime processedAt;
 protected ProcessedEventEntity(){}
 public ProcessedEventEntity(String consumerName,UUID eventId){this.consumerName=consumerName;this.eventId=eventId;this.processedAt=OffsetDateTime.now();}
 public String getConsumerName(){return consumerName;} public UUID getEventId(){return eventId;} public OffsetDateTime getProcessedAt(){return processedAt;}
}