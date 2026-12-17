package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.provider.application.ManageProviderPhotos;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import hu.medicalappointment.booking.review.application.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Nyilvános szakemberkereső és adatlap a páciensalkalmazásnak (csak {@link PublicProviderView} mezők). */
@RestController
@RequestMapping("/api/providers")
public class PublicProviderController {
 private final ProviderProfileJpaRepository profiles;
 private final PublicServiceCatalog catalog;
 private final ServiceCategoryJpaRepository categories;
 private final ReviewService reviews;
 private final ManageProviderPhotos photos;
 private final boolean bookingEnabled;

 public PublicProviderController(ProviderProfileJpaRepository profiles, PublicServiceCatalog catalog,
     ServiceCategoryJpaRepository categories, ReviewService reviews, ManageProviderPhotos photos,
     @org.springframework.beans.factory.annotation.Value("${booking.guest-bookings.enabled:false}") boolean bookingEnabled) {
  this.profiles = profiles;
  this.catalog = catalog;
  this.categories = categories;
  this.reviews = reviews;
  this.photos = photos;
  this.bookingEnabled = bookingEnabled;
 }

 @GetMapping
 public List<PublicProviderView> search(@RequestParam(defaultValue = "") String q,
     @RequestParam(defaultValue = "") String service, @RequestParam(required = false) UUID categoryId,
     @RequestParam(required = false) Double latitude, @RequestParam(required = false) Double longitude,
     @RequestParam(required = false) Double radiusKm) {
  if (q.length() > 120 || service.length() > 120) throw new IllegalArgumentException("A keresőszó túl hosszú.");
  if ((latitude == null) != (longitude == null) || (radiusKm != null && latitude == null)
      || (latitude != null && (!Double.isFinite(latitude) || latitude < -90 || latitude > 90))
      || (longitude != null && (!Double.isFinite(longitude) || longitude < -180 || longitude > 180))
      || (radiusKm != null && (!Double.isFinite(radiusKm) || radiusKm < 1 || radiusKm > 500))) {
   throw new IllegalArgumentException("Érvénytelen koordináta vagy sugár.");
  }
  String query = q.trim().toLowerCase(Locale.ROOT);
  String serviceQuery = service.trim().toLowerCase(Locale.ROOT);
  Map<UUID, List<ServiceOffering>> byProvider = catalog.findForPublishedProviders().stream()
      .collect(Collectors.groupingBy(ServiceOffering::getProviderProfileId));
  double radius = radiusKm == null ? 500 : radiusKm;
  List<PublicProviderViewController.ProviderCard> cards = profiles.findByStatus(ProviderProfile.Status.PUBLISHED).stream()
      .map(profile -> new PublicProviderViewController.ProviderCard(profile,
          byProvider.getOrDefault(profile.getId(), List.of())))
      .filter(card -> PublicProviderViewController.matches(card, query))
      .filter(card -> serviceQuery.isEmpty() || card.services().stream()
          .anyMatch(offering -> PublicProviderViewController.contains(offering.getName(), serviceQuery)))
      .filter(card -> categoryId == null || card.services().stream()
          .anyMatch(offering -> categoryId.equals(offering.getCategoryId())))
      .filter(card -> latitude == null || (card.provider().getLatitude() != null && card.provider().getLongitude() != null
          && AppointmentRanker.distanceKm(latitude, longitude, card.provider().getLatitude(),
              card.provider().getLongitude()) <= radius))
      .toList();
  Map<UUID, String> categoryNames = categoryNames(cards.stream().flatMap(card -> card.services().stream()).toList());
  Map<UUID, ReviewService.RatingView> ratings = reviews.ratings(cards.stream().map(card -> card.provider().getId()).toList());
  return cards.stream()
      .map(card -> PublicProviderView.of(card.provider(), card.services(), categoryNames,
          ratings.get(card.provider().getId()), List.of(), "", bookingEnabled))
      .toList();
 }

 @GetMapping("/{id}")
 public PublicProviderView get(@PathVariable UUID id) {
  ProviderProfile profile = profiles.findById(id).filter(p -> p.getStatus() == ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  List<ServiceOffering> offerings = catalog.findForPublishedProvider(id);
  String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
  return PublicProviderView.of(profile, offerings, categoryNames(offerings), reviews.ratings(List.of(id)).get(id),
      photos.list(id), baseUrl, bookingEnabled);
 }

 private Map<UUID, String> categoryNames(Collection<ServiceOffering> offerings) {
  return categories.findAllById(offerings.stream().map(ServiceOffering::getCategoryId).distinct().toList()).stream()
      .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName, (a, b) -> a));
 }
}
