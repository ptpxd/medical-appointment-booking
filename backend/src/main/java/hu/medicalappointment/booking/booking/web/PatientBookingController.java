package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class PatientBookingController {
 private final BookingJpaRepository bookings;
 private final UserJpaRepository users;
 private final CancelProviderBookingService cancellation;

 public PatientBookingController(BookingJpaRepository bookings, UserJpaRepository users,
     CancelProviderBookingService cancellation) {
  this.bookings = bookings; this.users = users; this.cancellation = cancellation;
 }

 @GetMapping("/{id}")
 public Booking get(@PathVariable UUID id, Principal principal) {
  var user = users.findByEmail(principal.getName()).orElseThrow();
  var booking = bookings.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  if (!booking.getPatientUserId().equals(user.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  return booking;
 }

 @DeleteMapping("/{id}")
 public Booking cancel(@PathVariable UUID id, Principal principal) {
  var user = users.findByEmail(principal.getName()).orElseThrow();
  try {
   return cancellation.cancelForPatient(user.getId(), id);
  } catch (SecurityException exception) {
   throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  }
 }
}
