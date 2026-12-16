package hu.medicalappointment.booking.booking.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventEntity;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Qualifier;
import io.micrometer.core.instrument.Counter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class CreateBookingService {
 private final AvailabilitySlotJpaRepository slots;
 private final BookingJpaRepository bookings;
 private final OutboxEventRepository outbox;
 private final UserJpaRepository users;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;
 private final Counter conflicts;

 public CreateBookingService(AvailabilitySlotJpaRepository slots, BookingJpaRepository bookings,
     OutboxEventRepository outbox, UserJpaRepository users, ProviderProfileJpaRepository profiles,
     ServiceOfferingJpaRepository services, @Qualifier("bookingConflictMeter") Counter conflicts){
  this.slots=slots; this.bookings=bookings; this.outbox=outbox;
  this.users=users; this.profiles=profiles; this.services=services;
  this.conflicts=conflicts;
 }

 @Transactional
 public Booking create(UUID patientId, UUID slotId, UUID key){
  return createMeasured(patientId, slotId, key).booking();
 }

 @Transactional
 public BookingResult createWithResult(UUID patientId, UUID slotId, UUID key) {
  return createMeasured(patientId, slotId, key);
 }

 private BookingResult createMeasured(UUID patientId, UUID slotId, UUID key) {
  try {
   return createBooking(patientId, slotId, key);
  } catch (ConflictException exception) {
   conflicts.increment();
   throw exception;
  }
 }

 private BookingResult createBooking(UUID patientId, UUID slotId, UUID key) {
  if(patientId == null || slotId == null || key == null) throw new IllegalArgumentException("Patient, slot and idempotency key are required");
  String payloadHash=hash(slotId.toString());
  var replay=bookings.findByPatientUserIdAndIdempotencyKey(patientId,key);
  if(replay.isPresent()) return replay(replay.get(), payloadHash);

  users.findForUpdate(patientId).orElseThrow(() -> new IllegalArgumentException("Patient not found"));
  replay=bookings.findByPatientUserIdAndIdempotencyKey(patientId,key);
  if(replay.isPresent()) return replay(replay.get(), payloadHash);

  var slot=slots.findForUpdate(slotId).orElseThrow(() -> new IllegalArgumentException("Slot not found"));
  var profile=profiles.findForUpdate(slot.getProviderProfileId())
      .orElseThrow(() -> new IllegalArgumentException("Provider not found"));
  var offering=services.findById(slot.getServiceId())
      .orElseThrow(() -> new IllegalArgumentException("Service not found"));
  if(profile.getStatus()!=ProviderProfile.Status.PUBLISHED
      || offering.getStatus()!=ServiceOffering.Status.ACTIVE
      || !offering.getProviderProfileId().equals(slot.getProviderProfileId())) {
   throw new ConflictException("Slot is not available", java.util.List.of());
  }
  if(slot.getStatus()!=AvailabilitySlot.Status.OPEN || !slot.getStartsAt().isAfter(OffsetDateTime.now())) {
   throw new ConflictException("Slot is not available", alternatives(patientId,slot));
  }

  slot.setStatus(AvailabilitySlot.Status.BOOKED); slots.save(slot);
  var booking=new Booking(UUID.randomUUID(),patientId,slot.getProviderProfileId(),slot.getServiceId(),slotId,slot.getStartsAt(),slot.getEndsAt(),key,payloadHash);
  bookings.saveAndFlush(booking);
  outbox.save(new OutboxEventEntity(UUID.randomUUID(),"Booking",booking.getId().toString(),"BookingConfirmed","{\"bookingId\":\""+booking.getId()+"\"}"));
  return new BookingResult(booking, false);
 }

 private BookingResult replay(Booking booking, String payloadHash) {
  if(!payloadHash.equals(booking.getPayloadHash())) throw new ConflictException("Idempotency key was already used for a different request", java.util.List.of());
  return new BookingResult(booking, true);
 }

 public record BookingResult(Booking booking, boolean replay) {}

 public java.util.List<AvailabilitySlot> alternatives(UUID patientId, AvailabilitySlot unavailable){
  return slots.findByProviderProfileIdAndServiceIdAndStatus(unavailable.getProviderProfileId(),unavailable.getServiceId(),AvailabilitySlot.Status.OPEN)
   .stream().filter(s -> s.getStatus()==AvailabilitySlot.Status.OPEN && s.getStartsAt().isAfter(OffsetDateTime.now())).limit(5).toList();
 }

 public static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}

 public static class ConflictException extends RuntimeException{
  private final java.util.List<AvailabilitySlot> alternatives;
  public ConflictException(String message,java.util.List<AvailabilitySlot> alternatives){super(message);this.alternatives=alternatives;}
  public java.util.List<AvailabilitySlot> getAlternatives(){return alternatives;}
 }
}