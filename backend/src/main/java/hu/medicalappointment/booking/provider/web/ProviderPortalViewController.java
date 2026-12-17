package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.common.web.NavigationModel;
import jakarta.servlet.http.HttpServletRequest;
import hu.medicalappointment.booking.availability.application.ManageAvailabilityService;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.CreateBookingService.ConflictException;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.catalog.application.ManageServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.application.ManageProviderProfileService;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class ProviderPortalViewController {
 private static final Logger log = LoggerFactory.getLogger(ProviderPortalViewController.class);
 private final ProviderProfileJpaRepository profiles;
 private final UserJpaRepository users;
 private final ServiceOfferingJpaRepository services;
 private final ServiceCategoryJpaRepository categories;
 private final AvailabilitySlotJpaRepository slots;
 private final BookingJpaRepository bookings;
 private final ManageProviderProfileService profileManager;
 private final ManageServiceCatalog serviceManager;
 private final ManageAvailabilityService availabilityManager;
 private final CancelProviderBookingService bookingManager;
 private final SettlementDirectory settlements;

 public ProviderPortalViewController(ProviderProfileJpaRepository profiles, UserJpaRepository users,
     ServiceOfferingJpaRepository services, ServiceCategoryJpaRepository categories,
     AvailabilitySlotJpaRepository slots, BookingJpaRepository bookings,
     ManageProviderProfileService profileManager, ManageServiceCatalog serviceManager,
     ManageAvailabilityService availabilityManager, CancelProviderBookingService bookingManager,
     SettlementDirectory settlements) {
  this.profiles = profiles;
  this.users = users;
  this.services = services;
  this.categories = categories;
  this.slots = slots;
  this.bookings = bookings;
  this.profileManager = profileManager;
  this.serviceManager = serviceManager;
  this.availabilityManager = availabilityManager;
  this.bookingManager = bookingManager;
  this.settlements = settlements;
 }

 @GetMapping("/provider/profile")
 public String editProfile(Principal principal, Model model) {
  User owner = currentUser(principal);
  ProviderProfile profile = profiles.findByOwnerUserId(owner.getId()).stream().findFirst()
      .orElseGet(() -> new ProviderProfile(UUID.randomUUID(), owner.getId()));
  model.addAttribute("profileForm", ProfileForm.from(profile,
      settlements.findById(profile.getSettlementId()).map(Settlement::getLabel).orElse("")));
  model.addAttribute("published", profile.getStatus() == ProviderProfile.Status.PUBLISHED);
  model.addAttribute("missingSettlement", profile.getSettlementId() == null && profile.getAddress() != null);
  addMapCenter(model, profile);
  return "provider/profile-edit";
 }

 /** A helyjelölő térkép kiinduló nézete: a profil jelenlegi helye, ennek hiányában az ország közepe. */
 private static void addMapCenter(Model model, ProviderProfile profile) {
  boolean located = profile.getLatitude() != null && profile.getLongitude() != null;
  model.addAttribute("mapCenterLatitude", located ? profile.getLatitude() : 47.16);
  model.addAttribute("mapCenterLongitude", located ? profile.getLongitude() : 19.50);
  model.addAttribute("mapCenterZoom", profile.isLocationPrecise() ? 17 : located ? 13 : 7);
 }

 /** Profil mentése a településlista és az opcionális térképi jelölő alapján ({@link ManageProviderProfileService#saveDetails}). */
 @PostMapping("/provider/profile")
 public String saveProfile(@ModelAttribute ProfileForm form, Principal principal, RedirectAttributes redirect, Model model) {
  User owner = currentUser(principal);
  ProviderProfile profile = profiles.findByOwnerUserId(owner.getId()).stream().findFirst()
      .orElseGet(() -> new ProviderProfile(UUID.randomUUID(), owner.getId()));
  try {
   profileManager.saveDetails(owner, new ManageProviderProfileService.ProfileDetails(form.displayName(),
       form.description(), form.publicContact(), form.settlement(), form.streetAddress(), form.latitude(), form.longitude()));
   redirect.addFlashAttribute("successMessage", "A profil mentése sikerült.");
   return "redirect:/provider/profile";
  } catch (IllegalArgumentException exception) {
   model.addAttribute("profileForm", form);
   model.addAttribute("published", profile.getStatus() == ProviderProfile.Status.PUBLISHED);
   model.addAttribute("errorMessage", exception.getMessage());
   addMapCenter(model, profile);
   return "provider/profile-edit";
  }
 }

 @PostMapping("/provider/profile/publish")
 public String publishProfile(Principal principal, RedirectAttributes redirect) {
  User owner = currentUser(principal);
  ProviderProfile profile = ownProfile(owner);
  try {
   profileManager.publish(owner, profile.getId());
   redirect.addFlashAttribute("successMessage", "A profil közzététele sikerült.");
  } catch (IllegalArgumentException | IllegalStateException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider/profile";
 }

 @PostMapping("/provider/profile/suspend")
 public String suspendProfile(Principal principal, RedirectAttributes redirect) {
  User owner = currentUser(principal);
  ProviderProfile profile = ownProfile(owner);
  profileManager.suspend(owner, profile.getId());
  redirect.addFlashAttribute("successMessage", "A profil visszavonása sikerült; a meglévő foglalások megmaradtak.");
  return "redirect:/provider/profile";
 }

 @GetMapping("/provider/services")
 public String serviceList(Principal principal, Model model) {
  ProviderProfile profile = ownProfile(currentUser(principal));
  model.addAttribute("profile", profile);
  model.addAttribute("services", services.findByProviderProfileId(profile.getId()));
  model.addAttribute("categories", categories.findByPredefinedTrueOrderByNameAsc());
  model.addAttribute("categoryNames", categories.findAllByOrderByNameAscIdAsc().stream()
      .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName)));
  return "provider/services";
 }

 @PostMapping("/provider/services")
 public String createService(@RequestParam String name, @RequestParam(required = false) String description,
     @RequestParam Integer durationMinutes, @RequestParam(required = false) UUID categoryId,
     Principal principal, RedirectAttributes redirect) {
  User owner = currentUser(principal);
  ProviderProfile profile = ownProfile(owner);
  try {
   serviceManager.create(owner.getId(), profile.getId(), name, description, durationMinutes, categoryId);
   redirect.addFlashAttribute("successMessage", "A szolgáltatás hozzáadása sikerült.");
  } catch (IllegalArgumentException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider/services";
 }

 @PostMapping("/provider/services/{serviceId}")
 public String updateService(@PathVariable UUID serviceId, @RequestParam String name,
     @RequestParam(required = false) String description, @RequestParam Integer durationMinutes,
     @RequestParam UUID categoryId, @RequestParam ServiceOffering.Status status,
     Principal principal, RedirectAttributes redirect) {
  User owner = currentUser(principal);
  ProviderProfile profile = ownProfile(owner);
  try {
   serviceManager.update(owner.getId(), profile.getId(), serviceId, name, description, durationMinutes, categoryId, status);
   redirect.addFlashAttribute("successMessage", "A szolgáltatás módosítása sikerült.");
  } catch (IllegalArgumentException | IllegalStateException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider/services";
 }

 @GetMapping("/provider/availability")
 public String availability(Principal principal, Model model) {
  ProviderProfile profile = ownProfile(currentUser(principal));
  List<ServiceOffering> providerServices = services.findByProviderProfileId(profile.getId()).stream()
      .filter(service -> service.getStatus() == ServiceOffering.Status.ACTIVE)
      .toList();
  ZoneId providerZone = ZoneId.of(profile.getTimeZone());
  List<ProviderSlotView> providerSlots = providerServices.stream()
      .flatMap(service -> slots.findByProviderProfileIdAndServiceIdAndStatus(
          profile.getId(), service.getId(), AvailabilitySlot.Status.OPEN).stream()
          .map(slot -> new ProviderSlotView(slot, service,
              slot.getStartsAt().atZoneSameInstant(providerZone),
              slot.getEndsAt().atZoneSameInstant(providerZone))))
      .toList();
  model.addAttribute("profile", profile);
  model.addAttribute("services", providerServices);
  model.addAttribute("slots", providerSlots);
  return "provider/availability";
 }

 @PostMapping("/provider/availability")
 public String createAvailability(@RequestParam UUID serviceId, @RequestParam LocalDateTime startsAt,
     @RequestParam LocalDateTime endsAt, Principal principal, RedirectAttributes redirect) {
  User owner = currentUser(principal);
  ProviderProfile profile = ownProfile(owner);
  try {
   ZoneId zone = ZoneId.of(profile.getTimeZone());
   availabilityManager.create(owner.getId(), profile.getId(), serviceId,
       resolveLocalTime(startsAt, zone), resolveLocalTime(endsAt, zone));
   redirect.addFlashAttribute("successMessage", "Az időpont megnyitása sikerült.");
  } catch (ManageAvailabilityService.ConflictException | IllegalArgumentException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider/availability";
 }

 @PostMapping("/provider/availability/{slotId}/edit")
 public String editAvailability(@PathVariable UUID slotId, @RequestParam LocalDateTime startsAt,
     @RequestParam LocalDateTime endsAt, Principal principal, RedirectAttributes redirect) {
  User owner = currentUser(principal);
  ProviderProfile profile = ownProfile(owner);
  try {
   ZoneId zone = ZoneId.of(profile.getTimeZone());
   availabilityManager.reschedule(owner.getId(), profile.getId(), slotId,
       resolveLocalTime(startsAt, zone), resolveLocalTime(endsAt, zone));
   redirect.addFlashAttribute("successMessage", "Az időpont módosítása sikerült.");
  } catch (ManageAvailabilityService.ConflictException | IllegalArgumentException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider/availability";
 }

 private OffsetDateTime resolveLocalTime(LocalDateTime value, ZoneId zone) {
  if (zone.getRules().getValidOffsets(value).size() != 1) {
   throw new IllegalArgumentException("Az időpont nem létezik vagy időátállítás miatt nem egyértelmű.");
  }
  return value.atZone(zone).toOffsetDateTime();
 }

 @PostMapping("/provider/availability/{slotId}/close")
 public String closeAvailability(@PathVariable UUID slotId, Principal principal, RedirectAttributes redirect) {
  User owner = currentUser(principal);
  ProviderProfile profile = ownProfile(owner);
  try {
   availabilityManager.close(owner.getId(), profile.getId(), slotId);
   redirect.addFlashAttribute("successMessage", "Az időpont lezárása sikerült.");
  } catch (ManageAvailabilityService.ConflictException | SecurityException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider/availability";
 }

 /** A szolgáltatói foglaláslista egy oldalán megjelenő tételek száma. */
 static final int BOOKINGS_PAGE_SIZE = 20;

 /**
  * Foglalások lapozva: alapból a közelgők (kezdés ≥ most) időrendben, "past" nézetben a korábbiak fordított
  * időrendben. A szűrés és a lapozás az adatbázisban történik; érvénytelen oldalszám az első oldalt adja.
  */
 @GetMapping("/provider/bookings")
 public String providerBookings(Principal principal, @RequestParam(defaultValue = "upcoming") String view,
     @RequestParam(defaultValue = "0") String page, Model model) {
  Map<UUID, ProviderProfile> ownProfiles = profiles.findByOwnerUserId(currentUser(principal).getId()).stream()
      .collect(Collectors.toMap(ProviderProfile::getId, Function.identity()));
  boolean past = "past".equals(view);
  int pageNumber = parsePage(page);
  OffsetDateTime now = OffsetDateTime.now();
  Slice<Booking> slice = ownProfiles.isEmpty() ? new SliceImpl<>(List.of())
      : past
          ? bookings.findByProviderProfileIdInAndStartsAtLessThan(ownProfiles.keySet(), now,
              PageRequest.of(pageNumber, BOOKINGS_PAGE_SIZE, Sort.by(Sort.Order.desc("startsAt"), Sort.Order.desc("id"))))
          : bookings.findByProviderProfileIdInAndStartsAtGreaterThanEqual(ownProfiles.keySet(), now,
              PageRequest.of(pageNumber, BOOKINGS_PAGE_SIZE, Sort.by(Sort.Order.asc("startsAt"), Sort.Order.asc("id"))));
  Map<UUID, ServiceOffering> bookedServices = services.findAllById(
          slice.getContent().stream().map(Booking::getServiceId).distinct().toList()).stream()
      .collect(Collectors.toMap(ServiceOffering::getId, Function.identity()));
  List<ProviderBookingView> providerBookings = slice.getContent().stream()
      .map(booking -> {
       ProviderProfile profile = ownProfiles.get(booking.getProviderProfileId());
       return new ProviderBookingView(booking, profile, bookedServices.get(booking.getServiceId()),
           booking.getStartsAt().atZoneSameInstant(ZoneId.of(profile.getTimeZone())));
      })
      .toList();
  model.addAttribute("bookings", providerBookings);
  model.addAttribute("view", past ? "past" : "upcoming");
  model.addAttribute("page", pageNumber);
  model.addAttribute("hasNext", slice.hasNext());
  model.addAttribute("hasPrevious", pageNumber > 0);
  return "provider/bookings";
 }

 private static int parsePage(String page) {
  try {
   return Math.max(0, Math.min(Integer.parseInt(page), 100_000));
  } catch (NumberFormatException exception) {
   return 0;
  }
 }

 @PostMapping("/provider/bookings/{bookingId}/cancel")
 public String cancelProviderBooking(@PathVariable UUID bookingId,
     @RequestParam(defaultValue = "PROVIDER_UNAVAILABLE") String reasonCode,
     Principal principal, RedirectAttributes redirect) {
  ProviderProfile profile = ownProfile(currentUser(principal));
  try {
   bookingManager.cancel(profile.getId(), bookingId, reasonCode);
   redirect.addFlashAttribute("successMessage", "A foglalás lemondása rögzítve lett.");
  } catch (ConflictException | SecurityException | IllegalArgumentException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider/bookings";
 }

 @ExceptionHandler(DataAccessException.class)
 @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
 public String handleStorageFailure(DataAccessException exception, Model model, HttpServletRequest request) {
  log.error("Unable to load provider portal data", exception);
  model.addAttribute("navigation", NavigationModel.from(request));
  model.addAttribute("errorMessage", "A szolgáltatói adatok most nem érhetők el. Próbálja újra később.");
  return "error/service-unavailable";
 }

 private ProviderProfile ownProfile(User owner) {
  return profiles.findByOwnerUserId(owner.getId()).stream().findFirst()
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Előbb hozza létre a szolgáltatói profilját."));
 }

 private User currentUser(Principal principal) {
  return users.findByEmail(principal.getName())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
 }

 /** {@code latitude}/{@code longitude}: a térképen megjelölt pontos hely; üres, ha nincs jelölő. */
 public record ProfileForm(String displayName, String description, String publicContact, String settlement,
     String streetAddress, Double latitude, Double longitude) {
  /** Település nélküli (régi) profilnál a korábbi szabad szöveges cím kerül az utcacím mezőbe, hogy ne vesszen el. */
  static ProfileForm from(ProviderProfile profile, String settlementLabel) {
   String street = profile.getSettlementId() == null ? profile.getAddress() : profile.getStreetAddress();
   return new ProfileForm(profile.getDisplayName(), profile.getDescription(), profile.getPublicContact(),
       settlementLabel, street, profile.isLocationPrecise() ? profile.getLatitude() : null,
       profile.isLocationPrecise() ? profile.getLongitude() : null);
  }
 }

 public record ProviderSlotView(AvailabilitySlot slot, ServiceOffering service,
     ZonedDateTime startsAt, ZonedDateTime endsAt) {}
 public record ProviderBookingView(Booking booking, ProviderProfile profile, ServiceOffering service,
     ZonedDateTime startsAt) {}
}