package hu.medicalappointment.booking.catalog.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Azok az ellátáskategóriák, amelyekben ténylegesen van közzétett, aktív szolgáltatás (kereső és ajánlás szűrője). */
@RestController
public class PublicCategoryController {
 private final PublicServiceCatalog catalog;
 private final ServiceCategoryJpaRepository categories;

 public PublicCategoryController(PublicServiceCatalog catalog, ServiceCategoryJpaRepository categories) {
  this.catalog = catalog;
  this.categories = categories;
 }

 public record PublicCategory(UUID id, String name) {}

 @GetMapping("/api/categories")
 public List<PublicCategory> list() {
  Set<UUID> used = catalog.findForPublishedProviders().stream().map(ServiceOffering::getCategoryId)
      .collect(Collectors.toSet());
  return categories.findAllByOrderByNameAscIdAsc().stream()
      .filter(category -> used.contains(category.getId()))
      .map(category -> new PublicCategory(category.getId(), category.getName()))
      .toList();
 }
}
