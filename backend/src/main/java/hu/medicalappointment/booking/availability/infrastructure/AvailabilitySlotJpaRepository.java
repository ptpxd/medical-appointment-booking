package hu.medicalappointment.booking.availability.infrastructure;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AvailabilitySlotJpaRepository extends JpaRepository<AvailabilitySlot, UUID> {
 List<AvailabilitySlot> findByProviderProfileIdAndServiceIdAndStatus(
     UUID providerId, UUID serviceId, AvailabilitySlot.Status status);

 @Query("""
     select slot from AvailabilitySlot slot
     where slot.providerProfileId = :providerId and slot.serviceId = :serviceId
       and slot.status = :status and slot.startsAt >= :lower and slot.endsAt <= :upper
       and slot.startsAt > :now
     """)
 List<AvailabilitySlot> findAvailableInWindow(@Param("providerId") UUID providerId,
     @Param("serviceId") UUID serviceId, @Param("status") AvailabilitySlot.Status status,
     @Param("lower") OffsetDateTime lower, @Param("upper") OffsetDateTime upper,
     @Param("now") OffsetDateTime now);

 @Query("""
     select count(slot) > 0 from AvailabilitySlot slot
     where slot.providerProfileId = :providerId and slot.status in :statuses
       and slot.startsAt < :end and slot.endsAt > :start
     """)
 boolean overlaps(@Param("providerId") UUID providerId, @Param("statuses") List<AvailabilitySlot.Status> statuses,
     @Param("start") OffsetDateTime start, @Param("end") OffsetDateTime end);

 @Query("""
     select count(slot) > 0 from AvailabilitySlot slot
     where slot.providerProfileId = :providerId and slot.id <> :slotId and slot.status in :statuses
       and slot.startsAt < :end and slot.endsAt > :start
     """)
 boolean overlapsOther(@Param("providerId") UUID providerId, @Param("slotId") UUID slotId,
     @Param("statuses") List<AvailabilitySlot.Status> statuses,
     @Param("start") OffsetDateTime start, @Param("end") OffsetDateTime end);

 boolean existsByServiceIdAndStatusInAndStartsAtAfter(UUID serviceId, List<AvailabilitySlot.Status> statuses,
     OffsetDateTime after);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select slot from AvailabilitySlot slot where slot.id = :id")
 Optional<AvailabilitySlot> findForUpdate(@Param("id") UUID id);
}
