package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/providers")
public class PublicProviderController {
 private final ProviderProfileJpaRepository profiles;
 private final PublicServiceCatalog catalog;

 public PublicProviderController(ProviderProfileJpaRepository profiles, PublicServiceCatalog catalog) {
  this.profiles = profiles;
  this.catalog = catalog;
 }

 @GetMapping
 public List<ProviderProfile> search(@RequestParam(defaultValue = "") String q,
     @RequestParam(defaultValue = "") String service, @RequestParam(required = false) Double latitude,
     @RequestParam(required = false) Double longitude, @RequestParam(required = false) Double radiusKm) {
  if (q.length() > 120 || service.length() > 120) throw new IllegalArgumentException("Search text is too long");
  if ((latitude == null) != (longitude == null) || (radiusKm != null && latitude == null)
      || (latitude != null && (!Double.isFinite(latitude) || latitude < -90 || latitude > 90))
      || (longitude != null && (!Double.isFinite(longitude) || longitude < -180 || longitude > 180))
      || (radiusKm != null && (!Double.isFinite(radiusKm) || radiusKm < 1 || radiusKm > 500))) {
   throw new IllegalArgumentException("Invalid search coordinates or radius");
  }
  String query = q.trim().toLowerCase(Locale.ROOT);
  String serviceQuery = service.trim().toLowerCase(Locale.ROOT);
  Map<UUID, List<ServiceOffering>> byProvider = catalog.findForPublishedProviders().stream()
      .collect(Collectors.groupingBy(ServiceOffering::getProviderProfileId));
  double radius = radiusKm == null ? 500 : radiusKm;
  return profiles.findByStatus(ProviderProfile.Status.PUBLISHED).stream()
      .map(profile -> new PublicProviderViewController.ProviderCard(profile,
          byProvider.getOrDefault(profile.getId(), List.of())))
      .filter(card -> PublicProviderViewController.matches(card, query))
      .filter(card -> serviceQuery.isEmpty() || card.services().stream()
          .anyMatch(offering -> PublicProviderViewController.contains(offering.getName(), serviceQuery)))
      .map(PublicProviderViewController.ProviderCard::provider)
      .filter(profile -> latitude == null || (profile.getLatitude() != null && profile.getLongitude() != null
          && AppointmentRanker.distanceKm(latitude, longitude, profile.getLatitude(), profile.getLongitude()) <= radius))
      .toList();
 }

 @GetMapping("/{id}")
 public ProviderProfile get(@PathVariable UUID id) {
  return profiles.findById(id).filter(profile -> profile.getStatus() == ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
 }
}
