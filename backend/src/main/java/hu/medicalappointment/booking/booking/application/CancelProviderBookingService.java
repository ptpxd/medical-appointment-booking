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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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

 private final TransactionTemplate transactions;

 public CancelProviderBookingService(BookingJpaRepository bookings, AvailabilitySlotJpaRepository slots,
     OutboxEventRepository outbox, BookingSlotRelease slotRelease, ObjectMapper json,
     PlatformTransactionManager transactionManager) {
  this.bookings = bookings; this.slots = slots; this.outbox = outbox;
  this.slotRelease = slotRelease; this.json = json;
  this.transactions = new TransactionTemplate(transactionManager);
 }

 public Booking cancel(UUID ownerProfileId, UUID bookingId, String reasonCode) {
  if (reasonCode == null || !List.of("PROVIDER_UNAVAILABLE", "OTHER").contains(reasonCode)) {
   throw new IllegalArgumentException("Invalid reasonCode");
  }
  return cancelBooking(bookingId, ownerProfileId, Actor.PROVIDER, reasonCode);
 }

 public Booking cancelForPatient(UUID patientId, UUID bookingId) {
  return cancelBooking(bookingId, patientId, Actor.PATIENT, "PATIENT_REQUEST");
 }

 /** A hívó már ellenőrizte a foglalás kezelő hivatkozását. */
 public Booking cancelForGuest(UUID bookingId) {
  return cancelBooking(bookingId, null, Actor.GUEST, "PATIENT_REQUEST");
 }

 /**
  * A slot azonosítóját zárolás nélkül olvassuk ki (zárolási sorrend: slot → foglalás). Ha közben egy
  * időpont-módosítás áthelyezte a foglalást, a zárolt foglalás már másik slotra mutat: ilyenkor a tranzakció
  * visszagördül, és az egész lemondás az új állapotból indul újra.
  */
 private Booking cancelBooking(UUID bookingId, UUID actorId, Actor actor, String reasonCode) {
  for (int attempt = 1; ; attempt++) {
   try {
    return transactions.execute(status -> cancelOnce(bookingId, actorId, actor, reasonCode));
   } catch (SlotMovedException moved) {
    if (attempt == 3) throw new CreateBookingService.ConflictException("A foglalás közben megváltozott. Töltse be újra, és próbálja újra.", List.of());
   }
  }
 }

 private Booking cancelOnce(UUID bookingId, UUID actorId, Actor actor, String reasonCode) {
  UUID slotId = bookings.findSlotId(bookingId).orElseThrow(BookingNotFoundException::new);
  var slot = slots.findForUpdate(slotId).orElseThrow();
  var booking = bookings.findForUpdate(bookingId).orElseThrow();
  if (!booking.getAvailabilitySlotId().equals(slotId)) throw new SlotMovedException();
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
   throw new CreateBookingService.ConflictException("Ez a foglalás már nem mondható le.", List.of());
  }
  if (slot.getStatus() != AvailabilitySlot.Status.BOOKED && slot.getStatus() != AvailabilitySlot.Status.CLOSED) {
   throw new CreateBookingService.ConflictException("Az időpont állapota ütközik a foglalással.", List.of());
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

 private static class SlotMovedException extends RuntimeException {}
}
