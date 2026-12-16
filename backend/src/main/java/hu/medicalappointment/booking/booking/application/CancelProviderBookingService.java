package hu.medicalappointment.booking.booking.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventEntity;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Foglalás lemondása a szolgáltató, a fiókos páciens vagy (kezelő hivatkozással) a vendég kérésére. */
@Service
public class CancelProviderBookingService {
 private enum Actor { PROVIDER, PATIENT, GUEST }

 private final BookingJpaRepository bookings;
 private final AvailabilitySlotJpaRepository slots;
 private final OutboxEventRepository outbox;
 private final BookingSlotRelease slotRelease;
 private final ObjectMapper json;

 public CancelProviderBookingService(BookingJpaRepository bookings, AvailabilitySlotJpaRepository slots,
     OutboxEventRepository outbox, BookingSlotRelease slotRelease, ObjectMapper json) {
  this.bookings = bookings; this.slots = slots; this.outbox = outbox;
  this.slotRelease = slotRelease; this.json = json;
 }

 @Transactional
 public Booking cancel(UUID ownerProfileId, UUID bookingId, String reasonCode) {
  if (reasonCode == null || !List.of("PROVIDER_UNAVAILABLE", "OTHER").contains(reasonCode)) {
   throw new IllegalArgumentException("Invalid reasonCode");
  }
  return cancelBooking(bookingId, ownerProfileId, Actor.PROVIDER, reasonCode);
 }

 @Transactional
 public Booking cancelForPatient(UUID patientId, UUID bookingId) {
  return cancelBooking(bookingId, patientId, Actor.PATIENT, "PATIENT_REQUEST");
 }

 /** A hívó már ellenőrizte a foglalás kezelő hivatkozását. */
 @Transactional
 public Booking cancelForGuest(UUID bookingId) {
  return cancelBooking(bookingId, null, Actor.GUEST, "PATIENT_REQUEST");
 }

 private Booking cancelBooking(UUID bookingId, UUID actorId, Actor actor, String reasonCode) {
  UUID slotId = bookings.findSlotId(bookingId).orElseThrow(BookingNotFoundException::new);
  var slot = slots.findForUpdate(slotId).orElseThrow();
  var booking = bookings.findForUpdate(bookingId).orElseThrow();
  boolean owner = switch (actor) {
   case PROVIDER -> booking.getProviderProfileId().equals(actorId);
   case PATIENT -> actorId.equals(booking.getPatientUserId());
   case GUEST -> booking.isGuest();
  };
  if (!owner) throw new SecurityException("Foreign booking");
  OffsetDateTime now = OffsetDateTime.now();
  boolean wasConfirmed = booking.getStatus() == Booking.Status.CONFIRMED;
  // A szolgáltató a még meg nem erősített vendégkérést is elutasíthatja.
  boolean cancellable = wasConfirmed
      || (actor == Actor.PROVIDER && booking.getStatus() == Booking.Status.PENDING_CONFIRMATION);
  if (!cancellable || !booking.getStartsAt().isAfter(now)) {
   throw new CreateBookingService.ConflictException("Booking cannot be cancelled", List.of());
  }
  if (slot.getStatus() != AvailabilitySlot.Status.BOOKED && slot.getStatus() != AvailabilitySlot.Status.CLOSED) {
   throw new CreateBookingService.ConflictException("Slot state conflicts with booking", List.of());
  }
  slotRelease.release(slot, now);
  booking.cancel(now);
  if (wasConfirmed) {
   try {
    String payload = json.writeValueAsString(Map.of("bookingId", bookingId, "reasonCode", reasonCode));
    outbox.save(new OutboxEventEntity(UUID.randomUUID(), "Booking", bookingId.toString(), "BookingCancelled", payload));
   } catch (JsonProcessingException e) {
    throw new IllegalStateException("Cannot serialize cancellation event", e);
   }
  }
  return booking;
 }

 public static class BookingNotFoundException extends RuntimeException {}
}
