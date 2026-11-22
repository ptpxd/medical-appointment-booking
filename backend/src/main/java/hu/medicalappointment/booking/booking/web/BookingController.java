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
  var replay=bookings.findByPatientUserIdAndIdempotencyKey(u.getId(),key);
  if(replay.isPresent()) return ResponseEntity.ok(replay.get());
  var b=service.create(u.getId(),request.availabilitySlotId(),key);
  return ResponseEntity.status(HttpStatus.CREATED).body(b);
 }

 @GetMapping("/me")
 public List<Booking> mine(Principal principal){
  User u=users.findByEmail(principal.getName()).orElseThrow();
  return bookings.findByPatientUserId(u.getId());
 }
}