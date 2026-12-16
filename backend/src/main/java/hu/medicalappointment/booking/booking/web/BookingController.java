package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
 private final CreateBookingService service;
 private final BookingJpaRepository bookings;
 private final UserJpaRepository users;

 public BookingController(CreateBookingService service,BookingJpaRepository bookings,UserJpaRepository users){this.service=service;this.bookings=bookings;this.users=users;}
 record CreateRequest(UUID availabilitySlotId){}

 @PostMapping
 public ResponseEntity<Booking> create(@RequestHeader("Idempotency-Key") UUID key,@RequestBody CreateRequest request,Principal principal){
  User u=users.findByEmail(principal.getName()).orElseThrow();
  var result=service.createWithResult(u.getId(),request.availabilitySlotId(),key);
  return ResponseEntity.status(result.replay() ? HttpStatus.OK : HttpStatus.CREATED).body(result.booking());
 }

 @GetMapping("/me")
 public List<Booking> mine(Principal principal, @RequestParam(required=false) Booking.Status status,
     @RequestParam(required=false) OffsetDateTime from, @RequestParam(required=false) OffsetDateTime to){
  if (from != null && to != null && !from.isBefore(to)) throw new IllegalArgumentException("from must precede to");
  User u=users.findByEmail(principal.getName()).orElseThrow();
  return bookings.findByPatientUserId(u.getId()).stream()
      .filter(booking -> status == null || booking.getStatus() == status)
      .filter(booking -> from == null || !booking.getStartsAt().isBefore(from))
      .filter(booking -> to == null || !booking.getEndsAt().isAfter(to)).toList();
 }
}