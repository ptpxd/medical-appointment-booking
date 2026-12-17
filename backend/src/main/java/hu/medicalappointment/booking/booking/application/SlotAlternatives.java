package hu.medicalappointment.booking.booking.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Szabad jövőbeli időpontok ugyanannál a szakembernél és szolgáltatásnál, időrendben (ütközéskor ajánlathoz). */
@Component
class SlotAlternatives {
 static final int CONFLICT_LIMIT = 5;
 private final AvailabilitySlotJpaRepository slots;

 SlotAlternatives(AvailabilitySlotJpaRepository slots) {
  this.slots = slots;
 }

 List<AvailabilitySlot> find(UUID providerId, UUID serviceId, UUID excludedSlotId, OffsetDateTime now, int limit) {
  return slots.findByProviderProfileIdAndServiceIdAndStatus(providerId, serviceId, AvailabilitySlot.Status.OPEN).stream()
      .filter(slot -> slot.getStartsAt().isAfter(now) && !slot.getId().equals(excludedSlotId))
      .sorted(Comparator.comparing(AvailabilitySlot::getStartsAt))
      .limit(limit)
      .toList();
 }
}
