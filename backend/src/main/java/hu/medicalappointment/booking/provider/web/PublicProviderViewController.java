package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.common.web.NavigationModel;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.provider.application.ManageProviderPhotos;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.review.application.ReviewService;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
public class PublicProviderViewController {
 private static final Logger log = LoggerFactory.getLogger(PublicProviderViewController.class);
 private final ProviderProfileJpaRepository profiles;
 private final PublicServiceCatalog catalog;
 private final AvailabilitySlotJpaRepository availability;
 private final boolean guestBookingEnabled;
 private final ReviewService reviews;
 private final ManageProviderPhotos photos;

 public PublicProviderViewController(ProviderProfileJpaRepository profiles, PublicServiceCatalog catalog,
     AvailabilitySlotJpaRepository availability,
     @org.springframework.beans.factory.annotation.Value("${booking.guest-bookings.enabled:false}") boolean guestBookingEnabled,
     ReviewService reviews, ManageProviderPhotos photos) {
  this.profiles = profiles;
  this.catalog = catalog;
  this.availability = availability;
  this.guestBookingEnabled = guestBookingEnabled;
  this.reviews = reviews;
  this.photos = photos;
 }

 @GetMapping("/")
 public String home(Model model) {
  addProviders(model, findProviders(""));
  return "home";
 }

 @GetMapping("/providers")
 public String search(@RequestParam(defaultValue = "") String q, Model model) {
  model.addAttribute("query", q);
  addProviders(model, findProviders(q));
  return "providers/search";
 }

 private void addProviders(Model model, List<ProviderCard> cards) {
  model.addAttribute("providers", cards);
  model.addAttribute("ratings", reviews.ratings(cards.stream().map(card -> card.provider().getId()).toList()));
 }

 @GetMapping("/providers/{providerId}")
 public String detail(@PathVariable UUID providerId, @RequestParam(required = false) UUID serviceId,
     @RequestParam(required = false) String day, @RequestParam(required = false) String month,
     @RequestParam(required = false) String slotId, CsrfToken csrfToken, Model model) {
  // A foglalási űrlap a hosszú oldal végén van: a CSRF-tokent (és vele a munkamenetet) a kirajzolás előtt kell létrehozni,
  // mert a válasz addigra már részben elküldődhet, és utána munkamenet nem nyitható (az oldal a naptár után félbeszakadna).
  if (csrfToken != null) csrfToken.getToken();
  ProviderProfile provider = profiles.findById(providerId)
      .filter(profile -> profile.getStatus() == ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  List<ServiceOffering> services = catalog.findForPublishedProvider(providerId);
  UUID selectedServiceId = serviceId == null && !services.isEmpty() ? services.get(0).getId() : serviceId;
  if (selectedServiceId != null && services.stream().noneMatch(service -> service.getId().equals(selectedServiceId))) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
  ZoneId providerZone = ZoneId.of(provider.getTimeZone());
  List<AvailabilityView> openSlots = selectedServiceId == null ? List.of()
      : availability.findByProviderProfileIdAndServiceIdAndStatus(providerId, selectedServiceId, AvailabilitySlot.Status.OPEN)
          .stream()
          .filter(slot -> slot.getStartsAt().isAfter(OffsetDateTime.now()))
          .sorted(Comparator.comparing(AvailabilitySlot::getStartsAt))
          .map(slot -> new AvailabilityView(slot.getId(), slot.getStartsAt().atZoneSameInstant(providerZone),
              slot.getEndsAt().atZoneSameInstant(providerZone), UUID.randomUUID()))
          .toList();
  model.addAttribute("provider", provider);
  model.addAttribute("services", services);
  model.addAttribute("selectedServiceId", selectedServiceId);
  model.addAttribute("availabilitySlots", openSlots);
  // Az ajánlásból érkező időpont (spec 013): ha még szabad, a napja nyílik meg, és ez az időpont lesz kiválasztva.
  AvailabilityView requestedSlot = openSlots.stream()
      .filter(slot -> slot.id().toString().equals(slotId)).findFirst().orElse(null);
  LocalDate requestedDay = SlotCalendar.parseDay(day);
  if (requestedDay == null && requestedSlot != null) requestedDay = requestedSlot.startsAt().toLocalDate();
  SlotCalendar calendar = SlotCalendar.of(openSlots, requestedDay, SlotCalendar.parseMonth(month));
  model.addAttribute("calendar", calendar);
  // Szabad időpont nélkül nincs naptár (null), így előválasztás sincs.
  UUID preselectedSlotId = calendar == null ? null
      : requestedSlot != null && requestedSlot.startsAt().toLocalDate().equals(calendar.selectedDay()) ? requestedSlot.id()
      : calendar.firstSlotId();
  model.addAttribute("preselectedSlotId", preselectedSlotId);
  model.addAttribute("guestBookingEnabled", guestBookingEnabled);
  model.addAttribute("bookingKey", UUID.randomUUID());
  model.addAttribute("photos", photos.list(providerId));
  model.addAttribute("reviewsEnabled", reviews.isAvailable());
  model.addAttribute("reviews", reviews.publicReviews(providerId));
  model.addAttribute("rating", reviews.ratings(List.of(providerId)).get(providerId));
  return "providers/detail";
 }

 @ExceptionHandler(DataAccessException.class)
 @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
 public String handleDataAccessFailure(DataAccessException exception, HttpServletRequest request, Model model) {
  log.error("Unable to load public provider view", exception);
  model.addAttribute("navigation", NavigationModel.from(request));
  model.addAttribute("errorMessage", "A keresés most nem érhető el. Kérjük, próbálja újra később.");
  model.addAttribute("providers", List.of());
  model.addAttribute("query", request.getParameter("q"));
  return "/".equals(request.getRequestURI()) ? "home" : "providers/search";
 }

 private List<ProviderCard> findProviders(String query) {
  String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
  Map<UUID, List<ServiceOffering>> servicesByProvider = catalog.findForPublishedProviders().stream()
      .collect(Collectors.groupingBy(ServiceOffering::getProviderProfileId));

  return profiles.findByStatus(ProviderProfile.Status.PUBLISHED).stream()
      .map(provider -> new ProviderCard(provider, servicesByProvider.getOrDefault(provider.getId(), List.of())))
      .filter(card -> matches(card, normalizedQuery))
      .toList();
 }

 static boolean matches(ProviderCard card, String query) {
  if (query.isEmpty()) return true;
  ProviderProfile provider = card.provider();
  if (contains(provider.getDisplayName(), query)
      || contains(provider.getAddress(), query)
      || contains(provider.getDescription(), query)) return true;
  return card.services().stream().anyMatch(service ->
      contains(service.getName(), query) || contains(service.getDescription(), query));
 }

 static boolean contains(String value, String query) {
  return value != null && value.toLowerCase(Locale.ROOT).contains(query);
 }

 public record ProviderCard(ProviderProfile provider, List<ServiceOffering> services) {}
 public record AvailabilityView(UUID id, ZonedDateTime startsAt, ZonedDateTime endsAt, UUID idempotencyKey) {}
}