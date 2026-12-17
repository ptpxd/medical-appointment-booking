package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Egy vendégfoglalás a publikus API-n. Csak érvényes kezelő vagy megerősítő jelsorral kérhető le, ezért a saját
 * név és e-mail cím szerepelhet benne; más páciens adata, fiók- vagy belső azonosító nem.
 */
public record GuestBookingView(UUID id, Booking.Status status, String statusLabel, Provider provider, Service service,
    OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime previousStartsAt,
    OffsetDateTime confirmationExpiresAt, String guestName, String guestEmail, boolean cancellable,
    boolean reschedulable) {

 public record Provider(UUID id, String name, String address) {}

 public record Service(UUID id, String name, Integer durationMinutes) {}

 public static GuestBookingView of(Booking booking, ProviderProfile provider, ServiceOffering service, OffsetDateTime now) {
  ZoneId zone = ZoneId.of(provider.getTimeZone() == null ? "Europe/Budapest" : provider.getTimeZone());
  boolean changeable = isChangeable(booking, now);
  boolean pending = booking.getStatus() == Booking.Status.PENDING_CONFIRMATION;
  return new GuestBookingView(booking.getId(), booking.getStatus(), booking.getStatus().getLabel(),
      new Provider(provider.getId(), provider.getDisplayName(), provider.getAddress()),
      new Service(service.getId(), service.getName(), service.getDurationMinutes()),
      local(booking.getStartsAt(), zone), local(booking.getEndsAt(), zone), local(booking.getPreviousStartsAt(), zone),
      pending ? local(booking.getConfirmationExpiresAt(), zone) : null,
      booking.getGuestName(), booking.getGuestEmail(), changeable, changeable);
 }

 /** Lemondható és módosítható: megerősített, még el nem kezdődött foglalás. */
 public static boolean isChangeable(Booking booking, OffsetDateTime now) {
  return booking.getStatus() == Booking.Status.CONFIRMED && booking.getStartsAt().isAfter(now);
 }

 private static OffsetDateTime local(OffsetDateTime time, ZoneId zone) {
  return time == null ? null : time.atZoneSameInstant(zone).toOffsetDateTime();
 }
}
