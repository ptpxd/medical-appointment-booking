package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.common.web.NavigationModel;
import jakarta.servlet.http.HttpServletRequest;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.CreateBookingService.ConflictException;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@Controller
public class PatientBookingViewController {
 private static final Logger log = LoggerFactory.getLogger(PatientBookingViewController.class);
 private final CreateBookingService createBooking;
 private final CancelProviderBookingService cancellation;
 private final BookingJpaRepository bookings;
 private final UserJpaRepository users;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;
 private final AvailabilitySlotJpaRepository slots;

 public PatientBookingViewController(CreateBookingService createBooking, CancelProviderBookingService cancellation, BookingJpaRepository bookings,
     UserJpaRepository users, ProviderProfileJpaRepository profiles,
     ServiceOfferingJpaRepository services, AvailabilitySlotJpaRepository slots) {
  this.createBooking = createBooking;
  this.cancellation = cancellation;
  this.bookings = bookings;
  this.users = users;
  this.profiles = profiles;
  this.services = services;
  this.slots = slots;
 }

 @PostMapping("/bookings")
 public String create(@RequestParam UUID availabilitySlotId, @RequestParam UUID idempotencyKey,
     Principal principal, RedirectAttributes redirect) {
  User patient = currentUser(principal);
  try {
   Booking booking = createBooking.create(patient.getId(), availabilitySlotId, idempotencyKey);
   return "redirect:/bookings/" + booking.getId();
  } catch (ConflictException exception) {
   redirect.addFlashAttribute("errorMessage", "Ezt az időpontot már nem lehet lefoglalni. Válasszon egy másik szabad időpontot.");
   return providerRedirect(availabilitySlotId, redirect);
  } catch (IllegalArgumentException exception) {
   redirect.addFlashAttribute("errorMessage", "A kiválasztott időpont már nem érhető el. Keressen új időpontot.");
   return providerRedirect(availabilitySlotId, redirect);
  } catch (DataAccessException exception) {
   log.error("Unable to confirm booking request for slot {}", availabilitySlotId, exception);
   redirect.addFlashAttribute("errorMessage", "A foglalás állapotát most nem tudjuk megerősíteni. Ellenőrizze a foglalásait, mielőtt újra próbálkozik.");
   return "redirect:/bookings/mine";
  }
 }

 @GetMapping("/bookings/mine")
 public String mine(Principal principal, Model model) {
  User patient = currentUser(principal);
  model.addAttribute("bookings", bookings.findByPatientUserId(patient.getId()).stream()
      .map(this::toView)
      .toList());
  return "bookings/mine";
 }

 @PostMapping("/bookings/{bookingId}/cancel")
 public String cancel(@PathVariable UUID bookingId, Principal principal, RedirectAttributes redirect) {
  try {
   cancellation.cancelForPatient(currentUser(principal).getId(), bookingId);
   redirect.addFlashAttribute("successMessage", "A foglalás lemondása rögzítve lett.");
  } catch (CancelProviderBookingService.BookingNotFoundException exception) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  } catch (ConflictException | SecurityException exception) {
   redirect.addFlashAttribute("errorMessage", "A foglalás nem mondható le.");
  }
  return "redirect:/bookings/mine";
 }

 @GetMapping("/bookings/{bookingId}")
 public String confirmation(@PathVariable UUID bookingId, Principal principal, Model model) {
  User patient = currentUser(principal);
  Booking booking = bookings.findById(bookingId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  if (!booking.getPatientUserId().equals(patient.getId())) {
   throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  }
  model.addAttribute("entry", toView(booking));
  return "bookings/confirmation";
 }

 @ExceptionHandler(DataAccessException.class)
 @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
 public String handleReadFailure(DataAccessException exception, Model model, HttpServletRequest request) {
  log.error("Unable to load patient booking view", exception);
  model.addAttribute("navigation", NavigationModel.from(request));
  model.addAttribute("bookings", List.of());
  model.addAttribute("errorMessage", "A foglalási adatok most nem érhetők el. Próbálja újra később.");
  return "bookings/mine";
 }

 private User currentUser(Principal principal) {
  return users.findByEmail(principal.getName())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
 }

 private BookingView toView(Booking booking) {
  ProviderProfile provider = profiles.findById(booking.getProviderProfileId())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  var slot = slots.findById(booking.getAvailabilitySlotId())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  ServiceOffering service = services.findById(slot.getServiceId())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  return new BookingView(booking, provider, service,
      booking.getStartsAt().atZoneSameInstant(ZoneId.of(provider.getTimeZone())));
 }

 private String providerRedirect(UUID slotId, RedirectAttributes redirect) {
  return slots.findById(slotId)
      .map(slot -> {
       redirect.addAttribute("serviceId", slot.getServiceId());
       return "redirect:/providers/" + slot.getProviderProfileId();
      })
      .orElse("redirect:/providers");
 }

 public record BookingView(Booking booking, ProviderProfile provider, ServiceOffering service, ZonedDateTime startsAt) {}
}
