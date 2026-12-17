package hu.medicalappointment.booking.catalog.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Egy közzétett szakember aktív szolgáltatásai; a mobilkliens ebből választ szolgáltatást a szabad időpontokhoz. */
@RestController
public class PublicServiceController {
 private final ProviderProfileJpaRepository profiles;
 private final PublicServiceCatalog catalog;
 private final ServiceCategoryJpaRepository categories;

 public PublicServiceController(ProviderProfileJpaRepository profiles, PublicServiceCatalog catalog,
     ServiceCategoryJpaRepository categories) {
  this.profiles = profiles;
  this.catalog = catalog;
  this.categories = categories;
 }

 public record PublicService(UUID id, String name, String description, Integer durationMinutes, String categoryName) {}

 @GetMapping("/api/providers/{providerId}/services")
 public List<PublicService> list(@PathVariable UUID providerId) {
  profiles.findById(providerId).filter(profile -> profile.getStatus() == ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  List<ServiceOffering> offerings = catalog.findForPublishedProvider(providerId);
  Map<UUID, String> categoryNames = categories.findAllById(offerings.stream().map(ServiceOffering::getCategoryId).toList())
      .stream().collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName, (a, b) -> a));
  return offerings.stream()
      .sorted(Comparator.comparing(ServiceOffering::getName, String.CASE_INSENSITIVE_ORDER))
      .map(offering -> new PublicService(offering.getId(), offering.getName(), offering.getDescription(),
          offering.getDurationMinutes(), categoryNames.get(offering.getCategoryId())))
      .toList();
 }
}
