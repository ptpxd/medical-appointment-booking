package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.booking.application.RescheduleBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Fiók nélküli foglalás a mobilkliensnek; ugyanazok a szabályok, mint a webes vendégfoglalásnál. A levélben kapott
 * jelsor az {@code X-Link-Token} fejlécben érkezik (nem a címben, így nem kerül naplóba).
 */
@RestController
@RequestMapping("/api/guest-bookings")
public class GuestBookingApiController {
 static final String TOKEN_HEADER = "X-Link-Token";

 private final GuestBookingService guestBookings;
 private final CancelProviderBookingService cancellation;
 private final RescheduleBookingService rescheduling;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;

 public GuestBookingApiController(GuestBookingService guestBookings, CancelProviderBookingService cancellation,
     RescheduleBookingService rescheduling, ProviderProfileJpaRepository profiles, ServiceOfferingJpaRepository services) {
  this.guestBookings = guestBookings;
  this.cancellation = cancellation;
  this.rescheduling = rescheduling;
  this.profiles = profiles;
  this.services = services;
 }

 public record BookingRequest(UUID availabilitySlotId, String guestName, String guestEmail, Boolean privacyAccepted) {}

 public record BookingRequestAccepted(UUID bookingId, Booking.Status status, OffsetDateTime confirmationExpiresAt,
     int holdMinutes) {}

 public record ConfirmedBooking(GuestBookingView booking, String manageToken) {}

 public record RescheduleRequest(UUID availabilitySlotId) {}

 public record ManageLinksRequest(String email) {}

 /** Az ismételt (azonos kulcsú, azonos tartalmú) kérés ugyanazt a foglalást adja vissza. */
 @PostMapping
 public ResponseEntity<BookingRequestAccepted> request(@RequestHeader("Idempotency-Key") UUID idempotencyKey,
     @RequestBody BookingRequest request) {
  Booking booking = guestBookings.request(request.availabilitySlotId(), idempotencyKey, request.guestName(),
      request.guestEmail(), Boolean.TRUE.equals(request.privacyAccepted()));
  OffsetDateTime expires = booking.getConfirmationExpiresAt() == null ? null
      : booking.getConfirmationExpiresAt().atZoneSameInstant(ZoneId.of("Europe/Budapest")).toOffsetDateTime();
  return ResponseEntity.status(HttpStatus.ACCEPTED)
      .body(new BookingRequestAccepted(booking.getId(), booking.getStatus(), expires, guestBookings.holdMinutes()));
 }

 /** Megerősítés a levélben kapott megerősítő jelsorral; a válasz a további kezeléshez szükséges jelsort is adja. */
 @PostMapping("/{bookingId}/confirm")
 public ConfirmedBooking confirm(@PathVariable UUID bookingId, @RequestHeader(TOKEN_HEADER) String token) {
  Booking booking = guestBookings.confirm(bookingId, token);
  return new ConfirmedBooking(view(booking), guestBookings.manageToken(bookingId));
 }

 @GetMapping("/{bookingId}")
 public GuestBookingView get(@PathVariable UUID bookingId, @RequestHeader(TOKEN_HEADER) String token) {
  return view(guestBookings.findForManagement(bookingId, token));
 }

 @DeleteMapping("/{bookingId}")
 public GuestBookingView cancel(@PathVariable UUID bookingId, @RequestHeader(TOKEN_HEADER) String token) {
  guestBookings.findForManagement(bookingId, token);
  return view(cancellation.cancelForGuest(bookingId));
 }

 @PostMapping("/{bookingId}/reschedule")
 public GuestBookingView reschedule(@PathVariable UUID bookingId, @RequestHeader(TOKEN_HEADER) String token,
     @RequestBody RescheduleRequest request) {
  guestBookings.findForManagement(bookingId, token);
  return view(rescheduling.reschedule(bookingId, request.availabilitySlotId()));
 }

 /** A válasz mindig ugyanaz; levél csak akkor megy ki, ha az e-mail címhez tartozik jövőbeli foglalás. */
 @PostMapping("/manage-links")
 public ResponseEntity<Void> manageLinks(@RequestBody ManageLinksRequest request) {
  guestBookings.requestManageLinks(request.email());
  return ResponseEntity.accepted().build();
 }

 private GuestBookingView view(Booking booking) {
  var provider = profiles.findById(booking.getProviderProfileId()).orElseThrow();
  var service = services.findById(booking.getServiceId()).orElseThrow();
  return GuestBookingView.of(booking, provider, service, OffsetDateTime.now());
 }
}
