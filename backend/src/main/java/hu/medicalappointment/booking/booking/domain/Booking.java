package hu.medicalappointment.booking.booking.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "booking")
public class Booking {
 @Id private UUID id;
 @Column(name = "patient_user_id") private UUID patientUserId;
 @Column(name = "provider_profile_id") private UUID providerProfileId;
 @Column(name = "service_id") private UUID serviceId;
 @Column(name = "availability_slot_id") private UUID availabilitySlotId;
 @Column(name = "starts_at") private OffsetDateTime startsAt;
 @Column(name = "ends_at") private OffsetDateTime endsAt;
 @Enumerated(EnumType.STRING) private Status status;
 @Column(name = "idempotency_key") private UUID idempotencyKey;
 @Column(name = "payload_hash") private String payloadHash;
 @Column(name = "cancelled_at") private OffsetDateTime cancelledAt;
 @Column(name = "guest_name") private String guestName;
 @Column(name = "guest_email") private String guestEmail;
 @Column(name = "privacy_accepted_at") private OffsetDateTime privacyAcceptedAt;
 @Column(name = "confirmation_expires_at") private OffsetDateTime confirmationExpiresAt;
 @Column(name = "confirmed_at") private OffsetDateTime confirmedAt;
 @Column(name = "previous_starts_at") private OffsetDateTime previousStartsAt;
 @Column(name = "rescheduled_at") private OffsetDateTime rescheduledAt;

 protected Booking() {}

 /** Fiókos páciens foglalása (REST API); azonnal megerősített. */
 public Booking(UUID id, UUID patientUserId, UUID providerProfileId, UUID serviceId, UUID slotId,
     OffsetDateTime startsAt, OffsetDateTime endsAt, UUID key, String payloadHash) {
  this.id = id;
  this.patientUserId = patientUserId;
  this.providerProfileId = providerProfileId;
  this.serviceId = serviceId;
  this.availabilitySlotId = slotId;
  this.startsAt = startsAt;
  this.endsAt = endsAt;
  this.status = Status.CONFIRMED;
  this.idempotencyKey = key;
  this.payloadHash = payloadHash;
 }

 /** Fiók nélküli foglalási kérés: e-mailes megerősítésig függő, a határidőig foglalja az időpontot. */
 public static Booking guestRequest(UUID id, String guestName, String guestEmail, UUID providerProfileId,
     UUID serviceId, UUID slotId, OffsetDateTime startsAt, OffsetDateTime endsAt, UUID key, String payloadHash,
     OffsetDateTime now, OffsetDateTime confirmationExpiresAt) {
  Booking booking = new Booking(id, null, providerProfileId, serviceId, slotId, startsAt, endsAt, key, payloadHash);
  booking.status = Status.PENDING_CONFIRMATION;
  booking.guestName = guestName;
  booking.guestEmail = guestEmail;
  booking.privacyAcceptedAt = now;
  booking.confirmationExpiresAt = confirmationExpiresAt;
  return booking;
 }

 @JsonIgnore public boolean isGuest() { return guestEmail != null; }

 public boolean awaitsConfirmation(OffsetDateTime now) {
  return status == Status.PENDING_CONFIRMATION && confirmationExpiresAt.isAfter(now);
 }

 public void confirm(OffsetDateTime at) {
  if (status != Status.PENDING_CONFIRMATION) throw new IllegalStateException("Booking is not pending");
  status = Status.CONFIRMED;
  confirmedAt = at;
 }

 public void expire() {
  if (status != Status.PENDING_CONFIRMATION) throw new IllegalStateException("Booking is not pending");
  status = Status.EXPIRED;
 }

 public void cancel(OffsetDateTime at) { status = Status.CANCELLED; cancelledAt = at; }

 /** Áthelyezés egy másik időpontra; az azonosító (és így a kezelő hivatkozás) nem változik. */
 public void reschedule(UUID slotId, OffsetDateTime newStartsAt, OffsetDateTime newEndsAt, OffsetDateTime at) {
  if (status != Status.CONFIRMED) throw new IllegalStateException("Only confirmed bookings can be rescheduled");
  previousStartsAt = startsAt;
  rescheduledAt = at;
  availabilitySlotId = slotId;
  startsAt = newStartsAt;
  endsAt = newEndsAt;
 }

 public UUID getId() { return id; }
 public UUID getPatientUserId() { return patientUserId; }
 public UUID getProviderProfileId() { return providerProfileId; }
 public UUID getServiceId() { return serviceId; }
 public UUID getAvailabilitySlotId() { return availabilitySlotId; }
 public OffsetDateTime getStartsAt() { return startsAt; }
 public OffsetDateTime getEndsAt() { return endsAt; }
 public Status getStatus() { return status; }
 @JsonIgnore public UUID getIdempotencyKey() { return idempotencyKey; }
 @JsonIgnore public String getPayloadHash() { return payloadHash; }
 public OffsetDateTime getCancelledAt() { return cancelledAt; }
 @JsonIgnore public String getGuestName() { return guestName; }
 @JsonIgnore public String getGuestEmail() { return guestEmail; }
 @JsonIgnore public OffsetDateTime getConfirmationExpiresAt() { return confirmationExpiresAt; }
 @JsonIgnore public OffsetDateTime getConfirmedAt() { return confirmedAt; }
 @JsonIgnore public OffsetDateTime getPreviousStartsAt() { return previousStartsAt; }
 @JsonIgnore public OffsetDateTime getRescheduledAt() { return rescheduledAt; }

 public enum Status {
  PENDING_CONFIRMATION("Megerősítésre vár"), CONFIRMED("Megerősítve"), CANCELLED("Lemondva"),
  COMPLETED("Teljesítve"), REJECTED("Elutasítva"), EXPIRED("Lejárt (nem erősítették meg)");
  private final String label;
  Status(String label) { this.label = label; }
  public String getLabel() { return label; }
 }
}
