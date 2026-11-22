package hu.medicalappointment.booking.common.infrastructure;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface ProcessedEventRepository extends JpaRepository<ProcessedEventEntity,UUID>{boolean existsByConsumerNameAndEventId(String consumerName,UUID eventId);}