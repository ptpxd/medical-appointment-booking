package hu.medicalappointment.booking.booking.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventEntity;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class CreateBookingService {
 private final AvailabilitySlotJpaRepository slots;
 private final BookingJpaRepository bookings;
 private final OutboxEventRepository outbox;

 public CreateBookingService(AvailabilitySlotJpaRepository slots, BookingJpaRepository bookings, OutboxEventRepository outbox){
  this.slots=slots; this.bookings=bookings; this.outbox=outbox;
 }

 @Transactional
 public Booking create(UUID patientId, UUID slotId, UUID key){
  var replay=bookings.findByPatientUserIdAndIdempotencyKey(patientId,key);
  if(replay.isPresent()) return replay.get();

  var slot=slots.findById(slotId).orElseThrow(() -> new IllegalArgumentException("Slot not found"));
  if(slot.getStatus()!=AvailabilitySlot.Status.OPEN || slot.getStartsAt().isBefore(OffsetDateTime.now())) {
   throw new ConflictException("Slot is not available", alternatives(patientId,slot));
  }

  String payloadHash=hash(slotId.toString());
  slot.setStatus(AvailabilitySlot.Status.BOOKED); slots.save(slot);
  var booking=new Booking(UUID.randomUUID(),patientId,slot.getProviderProfileId(),slot.getServiceId(),slotId,slot.getStartsAt(),slot.getEndsAt(),key,payloadHash);
  bookings.saveAndFlush(booking);
  outbox.save(new OutboxEventEntity(UUID.randomUUID(),"Booking",booking.getId().toString(),"BookingConfirmed","{\"bookingId\":\""+booking.getId()+"\"}"));
  return booking;
 }

 public java.util.List<AvailabilitySlot> alternatives(UUID patientId, AvailabilitySlot unavailable){
  return slots.findByProviderProfileIdAndServiceIdAndStatus(unavailable.getProviderProfileId(),unavailable.getServiceId(),AvailabilitySlot.Status.OPEN)
   .stream().filter(s -> s.getStatus()==AvailabilitySlot.Status.OPEN && s.getStartsAt().isAfter(OffsetDateTime.now())).limit(5).toList();
 }

 public static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}

 public static class ConflictException extends RuntimeException{
  private final java.util.List<AvailabilitySlot> alternatives;
  public ConflictException(String message,java.util.List<AvailabilitySlot> alternatives){super(message);this.alternatives=alternatives;}
  public java.util.List<AvailabilitySlot> getAlternatives(){return alternatives;}
 }
}