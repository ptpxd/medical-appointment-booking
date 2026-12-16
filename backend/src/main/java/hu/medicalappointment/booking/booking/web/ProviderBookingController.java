package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/provider/bookings")
public class ProviderBookingController {
 private final BookingJpaRepository bookings;
 private final ProviderProfileJpaRepository profiles;
 private final UserJpaRepository users;
 private final CancelProviderBookingService cancellation;

 public ProviderBookingController(BookingJpaRepository bookings, ProviderProfileJpaRepository profiles,
     UserJpaRepository users, CancelProviderBookingService cancellation) {
  this.bookings = bookings; this.profiles = profiles; this.users = users; this.cancellation = cancellation;
 }

 @GetMapping
 public List<Booking> mine(Principal principal, @RequestParam(required=false) OffsetDateTime from,
     @RequestParam(required=false) OffsetDateTime to) {
  if (from != null && to != null && !from.isBefore(to)) throw new IllegalArgumentException("from must precede to");
  var owner = users.findByEmail(principal.getName()).orElseThrow();
  var ids = profiles.findByOwnerUserId(owner.getId()).stream().map(p -> p.getId()).toList();
  return bookings.findAll().stream().filter(b -> ids.contains(b.getProviderProfileId()))
      .filter(b -> from == null || !b.getStartsAt().isBefore(from))
      .filter(b -> to == null || !b.getEndsAt().isAfter(to)).toList();
 }

 record CancelInput(String reasonCode) {}

 @PostMapping("/{bookingId}/cancel")
 public Booking cancel(@PathVariable UUID bookingId, @RequestBody CancelInput input, Principal principal) {
  var owner = users.findByEmail(principal.getName()).orElseThrow();
  var booking = bookings.findById(bookingId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  boolean ownsProfile = profiles.findByOwnerUserId(owner.getId()).stream()
      .anyMatch(profile -> profile.getId().equals(booking.getProviderProfileId()));
  if (!ownsProfile) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  return cancellation.cancel(booking.getProviderProfileId(), bookingId, input.reasonCode());
 }
}
