package hu.medicalappointment.booking.booking.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.common.infrastructure.EmailOutbox;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventEntity;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import io.micrometer.core.instrument.Counter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Megerősített vendégfoglalás áthelyezése ugyanannál a szakembernél ugyanarra a szolgáltatásra, egyetlen
 * tranzakcióban: az új időpont lefoglalása és a régi felszabadítása együtt sikerül vagy együtt marad el.
 *
 * <p>Zárolási sorrend: a két slot azonosító szerint növekvő sorrendben, majd a szolgáltatói profil, végül a
 * foglalás. A foglalás és a lemondás is slot → (profil →) foglalás sorrendben zárol, ezért a rendezett
 * slotzárolás mellett két egymás slotjára tartó módosítás sem kerülhet holtpontba.
 */
@Service
public class RescheduleBookingService {
 private final BookingJpaRepository bookings;
 private final AvailabilitySlotJpaRepository slots;
 private final ProviderProfileJpaRepository profiles;
 private final BookingSlotRelease slotRelease;
 private final OutboxEventRepository events;
 private final EmailOutbox emails;
 private final ObjectMapper json;
 private final Counter conflicts;
 private final SlotAlternatives slotAlternatives;

 public RescheduleBookingService(BookingJpaRepository bookings, AvailabilitySlotJpaRepository slots,
     ProviderProfileJpaRepository profiles, BookingSlotRelease slotRelease, OutboxEventRepository events,
     EmailOutbox emails, ObjectMapper json, @Qualifier("bookingConflictMeter") Counter conflicts,
     SlotAlternatives slotAlternatives) {
  this.bookings = bookings;
  this.slots = slots;
  this.profiles = profiles;
  this.slotRelease = slotRelease;
  this.events = events;
  this.emails = emails;
  this.json = json;
  this.conflicts = conflicts;
  this.slotAlternatives = slotAlternatives;
 }

 /** A hívó már ellenőrizte a foglalás kezelő hivatkozását. */
 @Transactional
 public Booking reschedule(UUID bookingId, UUID newSlotId) {
  if (newSlotId == null) throw new GuestBookingService.InvalidRequestException("availabilitySlotId", "Válasszon új időpontot.");
  UUID currentSlotId = bookings.findSlotId(bookingId).orElseThrow(GuestBookingService.InvalidLinkException::new);
  if (currentSlotId.equals(newSlotId)) {
   throw new GuestBookingService.InvalidRequestException("availabilitySlotId", "Ez a foglalás már ezen az időponton van.");
  }
  Map<UUID, AvailabilitySlot> locked = new LinkedHashMap<>();
  for (UUID slotId : Stream.of(currentSlotId, newSlotId).sorted().toList()) {
   slots.findForUpdate(slotId).ifPresent(slot -> locked.put(slotId, slot));
  }
  AvailabilitySlot newSlot = locked.get(newSlotId);
  if (newSlot == null) {
   throw new GuestBookingService.InvalidRequestException("availabilitySlotId", "A kiválasztott időpont nem található.");
  }
  AvailabilitySlot oldSlot = locked.get(currentSlotId);
  profiles.findForUpdate(newSlot.getProviderProfileId()).orElseThrow();
  Booking booking = bookings.findForUpdate(bookingId).orElseThrow(GuestBookingService.InvalidLinkException::new);
  if (!booking.isGuest()) throw new GuestBookingService.InvalidLinkException();
  if (!booking.getAvailabilitySlotId().equals(currentSlotId)) {
   // Egy párhuzamos módosítás közben áthelyezte a foglalást; a mostani kérés egy már nem létező állapotra épült.
   throw conflict(new CreateBookingService.ConflictException("A foglalás közben megváltozott. Töltse be újra, és próbálja újra.", List.of()));
  }
  OffsetDateTime now = OffsetDateTime.now();
  if (booking.getStatus() != Booking.Status.CONFIRMED || !booking.getStartsAt().isAfter(now) || oldSlot == null) {
   throw new NotReschedulableException();
  }
  if (!newSlot.getProviderProfileId().equals(booking.getProviderProfileId())
      || !newSlot.getServiceId().equals(booking.getServiceId())) {
   throw new GuestBookingService.InvalidRequestException("availabilitySlotId",
       "Csak ugyanannál a szakembernél, ugyanarra a szolgáltatásra lehet időpontot módosítani.");
  }
  if (newSlot.getStatus() != AvailabilitySlot.Status.OPEN || !slotRelease.isBookable(newSlot, now)) {
   throw conflict(new CreateBookingService.ConflictException("Ez az időpont már nem foglalható.", alternatives(booking, now, SlotAlternatives.CONFLICT_LIMIT)));
  }

  OffsetDateTime previousStartsAt = booking.getStartsAt();
  slotRelease.release(oldSlot, now);
  newSlot.setStatus(AvailabilitySlot.Status.BOOKED);
  booking.reschedule(newSlot.getId(), newSlot.getStartsAt(), newSlot.getEndsAt(), now);
  bookings.saveAndFlush(booking);
  events.save(new OutboxEventEntity(UUID.randomUUID(), "Booking", bookingId.toString(), "BookingRescheduled",
      payload(bookingId, currentSlotId, previousStartsAt)));
  emails.enqueue(GuestBookingService.RESCHEDULED_EMAIL, bookingId, booking.getGuestEmail());
  return booking;
 }

 /** Szabad jövőbeli időpontok a foglalás szakemberénél és szolgáltatásánál, időrendben, a jelenlegi nélkül. */
 @Transactional(readOnly = true)
 public List<AvailabilitySlot> options(Booking booking, int limit) {
  return alternatives(booking, OffsetDateTime.now(), limit);
 }

 private List<AvailabilitySlot> alternatives(Booking booking, OffsetDateTime now, int limit) {
  return slotAlternatives.find(booking.getProviderProfileId(), booking.getServiceId(), booking.getAvailabilitySlotId(),
      now, limit);
 }

 private String payload(UUID bookingId, UUID previousSlotId, OffsetDateTime previousStartsAt) {
  try {
   return json.writeValueAsString(Map.of("bookingId", bookingId, "previousSlotId", previousSlotId,
       "previousStartsAt", previousStartsAt.toString()));
  } catch (JsonProcessingException exception) {
   throw new IllegalStateException("Cannot serialize reschedule event", exception);
  }
 }

 private CreateBookingService.ConflictException conflict(CreateBookingService.ConflictException exception) {
  conflicts.increment();
  return exception;
 }

 /** A foglalás nem módosítható: nem megerősített, már elkezdődött, vagy lemondták. */
 public static class NotReschedulableException extends RuntimeException {
  public NotReschedulableException() { super("Ez a foglalás már nem módosítható."); }
 }
}
