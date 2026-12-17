package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.CreateBookingService.ConflictException;
import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.booking.application.RescheduleBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

/** Fiók nélküli foglalás: kérés, e-mailes megerősítés, kezelés és lemondás hivatkozással. */
@Controller
public class GuestBookingViewController {
 private static final Logger log = LoggerFactory.getLogger(GuestBookingViewController.class);
 private final GuestBookingService guestBookings;
 private final CancelProviderBookingService cancellation;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;
 private final AvailabilitySlotJpaRepository slots;
 private final RescheduleBookingService rescheduling;
 private static final int RESCHEDULE_OPTIONS = 20;

 public GuestBookingViewController(GuestBookingService guestBookings, CancelProviderBookingService cancellation,
     ProviderProfileJpaRepository profiles, ServiceOfferingJpaRepository services, AvailabilitySlotJpaRepository slots,
     RescheduleBookingService rescheduling) {
  this.guestBookings = guestBookings;
  this.cancellation = cancellation;
  this.rescheduling = rescheduling;
  this.profiles = profiles;
  this.services = services;
  this.slots = slots;
 }

 @PostMapping("/bookings")
 public String request(@RequestParam(required = false) UUID availabilitySlotId, @RequestParam UUID idempotencyKey,
     @RequestParam(required = false) String guestName, @RequestParam(required = false) String guestEmail,
     @RequestParam(defaultValue = "false") boolean privacyAccepted, RedirectAttributes redirect) {
  try {
   guestBookings.request(availabilitySlotId, idempotencyKey, guestName, guestEmail, privacyAccepted);
   return "redirect:/bookings/requested";
  } catch (GuestBookingService.InvalidRequestException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  } catch (ConflictException exception) {
   redirect.addFlashAttribute("errorMessage", "Ezt az időpontot már nem lehet lefoglalni. Válasszon egy másik szabad időpontot.");
  } catch (GuestBookingService.UnavailableException exception) {
   redirect.addFlashAttribute("errorMessage", "Az online foglalás jelenleg nem érhető el.");
  } catch (DataAccessException exception) {
   log.error("Unable to store guest booking request for slot {}", availabilitySlotId, exception);
   redirect.addFlashAttribute("errorMessage", "A foglalást most nem tudtuk rögzíteni. Ha kapott megerősítő levelet, az érvényes; különben próbálja újra később.");
  }
  redirect.addFlashAttribute("guestName", guestName);
  redirect.addFlashAttribute("guestEmail", guestEmail);
  return providerRedirect(availabilitySlotId, redirect);
 }

 @GetMapping("/bookings/requested")
 public String requested(Model model) {
  model.addAttribute("holdMinutes", guestBookings.holdMinutes());
  return "bookings/requested";
 }

 @GetMapping("/bookings/confirm")
 public String confirmPage(@RequestParam UUID id, @RequestParam String token, Model model) {
  Booking booking = withLink(() -> guestBookings.findForConfirmation(id, token));
  model.addAttribute("entry", toView(booking));
  model.addAttribute("token", token);
  model.addAttribute("pending", booking.awaitsConfirmation(OffsetDateTime.now()));
  if (booking.getStatus() == Booking.Status.CONFIRMED) {
   return "redirect:/bookings/manage?id=" + id + "&token=" + guestBookings.manageToken(id);
  }
  return "bookings/confirm";
 }

 @PostMapping("/bookings/confirm")
 public String confirm(@RequestParam UUID id, @RequestParam String token, RedirectAttributes redirect) {
  try {
   withLink(() -> guestBookings.confirm(id, token));
   redirect.addFlashAttribute("successMessage", "Foglalását megerősítettük. A visszaigazolást e-mailben is elküldtük.");
   return "redirect:/bookings/manage?id=" + id + "&token=" + guestBookings.manageToken(id);
  } catch (GuestBookingService.ConfirmationFailedException exception) {
   redirect.addFlashAttribute("errorMessage", "A foglalás már nem erősíthető meg: a határidő lejárt, vagy az időpont már nem foglalható.");
   return "redirect:/bookings/confirm?id=" + id + "&token=" + token;
  }
 }

 @GetMapping("/bookings/manage")
 public String manage(@RequestParam UUID id, @RequestParam String token, Model model) {
  Booking booking = withLink(() -> guestBookings.findForManagement(id, token));
  model.addAttribute("entry", toView(booking));
  model.addAttribute("token", token);
  boolean changeable = GuestBookingView.isChangeable(booking, OffsetDateTime.now());
  model.addAttribute("cancellable", changeable);
  model.addAttribute("reschedulable", changeable);
  if (changeable) {
   ZoneId zone = zone(booking);
   model.addAttribute("rescheduleOptions", rescheduling.options(booking, RESCHEDULE_OPTIONS).stream()
       .map(slot -> new SlotOption(slot.getId(), slot.getStartsAt().atZoneSameInstant(zone))).toList());
  }
  return "bookings/manage";
 }

 @PostMapping("/bookings/manage/reschedule")
 public String reschedule(@RequestParam UUID id, @RequestParam String token,
     @RequestParam(required = false) UUID availabilitySlotId, RedirectAttributes redirect) {
  withLink(() -> guestBookings.findForManagement(id, token));
  try {
   rescheduling.reschedule(id, availabilitySlotId);
   redirect.addFlashAttribute("successMessage", "Az időpontot módosítottuk. A visszaigazolást e-mailben is elküldtük.");
  } catch (GuestBookingService.InvalidRequestException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  } catch (ConflictException exception) {
   redirect.addFlashAttribute("errorMessage", "Ez az időpont közben elkelt vagy már nem foglalható. Válasszon egy másikat.");
  } catch (RescheduleBookingService.NotReschedulableException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/bookings/manage?id=" + id + "&token=" + token;
 }

 /** Egy választható új időpont a kezelőoldalon, a szolgáltató időzónájában. */
 public record SlotOption(UUID id, ZonedDateTime startsAt) {}

 @PostMapping("/bookings/manage/cancel")
 public String cancel(@RequestParam UUID id, @RequestParam String token, RedirectAttributes redirect) {
  withLink(() -> guestBookings.findForManagement(id, token));
  try {
   cancellation.cancelForGuest(id);
   redirect.addFlashAttribute("successMessage", "A foglalást lemondtuk; az időpont felszabadult.");
  } catch (ConflictException exception) {
   redirect.addFlashAttribute("errorMessage", "Ez a foglalás már nem mondható le.");
  }
  return "redirect:/bookings/manage?id=" + id + "&token=" + token;
 }

 @GetMapping("/bookings/manage-request")
 public String manageRequestForm() {
  return "bookings/manage-request";
 }

 @PostMapping("/bookings/manage-request")
 public String manageRequest(@RequestParam(required = false) String email, RedirectAttributes redirect) {
  try {
   guestBookings.requestManageLinks(email);
   redirect.addFlashAttribute("successMessage",
       "Ha ehhez az e-mail címhez tartozik jövőbeli foglalás, néhány percen belül levelet küldünk a kezelő hivatkozásokkal.");
  } catch (GuestBookingService.UnavailableException exception) {
   redirect.addFlashAttribute("errorMessage", "A foglaláskezelés jelenleg nem érhető el.");
  }
  return "redirect:/bookings/manage-request";
 }

 /** Hamis, idegen vagy nem létező hivatkozás: ugyanaz a 404, adat nélkül. */
 private Booking withLink(java.util.function.Supplier<Booking> action) {
  try {
   return action.get();
  } catch (GuestBookingService.InvalidLinkException exception) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
 }

 private BookingView toView(Booking booking) {
  ProviderProfile provider = profiles.findById(booking.getProviderProfileId())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  ServiceOffering service = services.findById(booking.getServiceId())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  ZoneId zone = ZoneId.of(provider.getTimeZone());
  return new BookingView(booking, provider, service, booking.getStartsAt().atZoneSameInstant(zone),
      booking.getPreviousStartsAt() == null ? null : booking.getPreviousStartsAt().atZoneSameInstant(zone));
 }

 private ZoneId zone(Booking booking) {
  return profiles.findById(booking.getProviderProfileId()).map(p -> ZoneId.of(p.getTimeZone()))
      .orElse(ZoneId.of("Europe/Budapest"));
 }

 private String providerRedirect(UUID slotId, RedirectAttributes redirect) {
  if (slotId == null) return "redirect:/providers";
  return slots.findById(slotId)
      .map(slot -> {
       redirect.addAttribute("serviceId", slot.getServiceId());
       return "redirect:/providers/" + slot.getProviderProfileId();
      })
      .orElse("redirect:/providers");
 }

 public record BookingView(Booking booking, ProviderProfile provider, ServiceOffering service, ZonedDateTime startsAt,
     ZonedDateTime previousStartsAt) {}
}
