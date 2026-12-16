package hu.medicalappointment.booking.booking.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventEntity;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CancelProviderBookingService {
 private final BookingJpaRepository bookings;
 private final AvailabilitySlotJpaRepository slots;
 private final OutboxEventRepository outbox;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;
 private final ObjectMapper json;

 public CancelProviderBookingService(BookingJpaRepository bookings, AvailabilitySlotJpaRepository slots,
     OutboxEventRepository outbox, ProviderProfileJpaRepository profiles,
     ServiceOfferingJpaRepository services, ObjectMapper json) {
  this.bookings = bookings; this.slots = slots; this.outbox = outbox;
  this.profiles = profiles; this.services = services; this.json = json;
 }

 @Transactional
 public Booking cancel(UUID ownerProfileId, UUID bookingId, String reasonCode) {
  if (reasonCode == null || !List.of("PROVIDER_UNAVAILABLE", "OTHER").contains(reasonCode)) {
   throw new IllegalArgumentException("Invalid reasonCode");
  }
  return cancelBooking(bookingId, ownerProfileId, false, reasonCode);
 }

 @Transactional
 public Booking cancelForPatient(UUID patientId, UUID bookingId) {
  return cancelBooking(bookingId, patientId, true, "PATIENT_REQUEST");
 }

 private Booking cancelBooking(UUID bookingId, UUID actorId, boolean patient, String reasonCode) {
  UUID slotId = bookings.findSlotId(bookingId).orElseThrow(BookingNotFoundException::new);
  var slot = slots.findForUpdate(slotId).orElseThrow();
  var booking = bookings.findForUpdate(bookingId).orElseThrow();
  if (!(patient ? booking.getPatientUserId() : booking.getProviderProfileId()).equals(actorId)) {
   throw new SecurityException("Foreign booking");
  }
  OffsetDateTime now = OffsetDateTime.now();
  if (booking.getStatus() != Booking.Status.CONFIRMED || !booking.getStartsAt().isAfter(now)) {
   throw new CreateBookingService.ConflictException("Booking cannot be cancelled", List.of());
  }
  if (slot.getStatus() != AvailabilitySlot.Status.BOOKED && slot.getStatus() != AvailabilitySlot.Status.CLOSED) {
   throw new CreateBookingService.ConflictException("Slot state conflicts with booking", List.of());
  }
  var profile = profiles.findById(booking.getProviderProfileId()).orElseThrow();
  var offering = services.findById(slot.getServiceId()).orElseThrow();
  if (slot.getStatus() == AvailabilitySlot.Status.BOOKED) {
   boolean valid = slot.getStartsAt().isAfter(now)
       && profile.getStatus() == ProviderProfile.Status.PUBLISHED
       && offering.getStatus() == ServiceOffering.Status.ACTIVE
       && offering.getProviderProfileId().equals(profile.getId());
   slot.setStatus(valid ? AvailabilitySlot.Status.OPEN : AvailabilitySlot.Status.CLOSED);
  }
  booking.cancel(now);
  try {
   String payload = json.writeValueAsString(Map.of("bookingId", bookingId, "reasonCode", reasonCode));
   outbox.save(new OutboxEventEntity(UUID.randomUUID(), "Booking", bookingId.toString(), "BookingCancelled", payload));
  } catch (JsonProcessingException e) {
   throw new IllegalStateException("Cannot serialize cancellation event", e);
  }
  return booking;
 }

 public static class BookingNotFoundException extends RuntimeException {}
}
