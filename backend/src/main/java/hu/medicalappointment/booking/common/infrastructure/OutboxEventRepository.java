package hu.medicalappointment.booking.common.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, UUID> {
 List<OutboxEventEntity> findByPublishedAtIsNull();

 List<OutboxEventEntity> findByPublishedAtIsNullAndNextAttemptAtLessThanEqualOrderByOccurredAtAsc(
     OffsetDateTime now, Pageable page);

 @Query(value = """
     select * from outbox_event
     where published_at is null and next_attempt_at <= :now
     order by occurred_at, event_id
     limit :limit for update skip locked
     """, nativeQuery = true)
 List<OutboxEventEntity> lockDue(@Param("now") OffsetDateTime now, @Param("limit") int limit);
}
