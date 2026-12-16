package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import jakarta.servlet.http.HttpServletResponse;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.application.RecommendAppointmentsService;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
public class RecommendationViewController {
 private static final Logger log = LoggerFactory.getLogger(RecommendationViewController.class);
 private final RecommendAppointmentsService recommendations;
 private final PublicServiceCatalog catalog;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceCategoryJpaRepository categories;

 public RecommendationViewController(RecommendAppointmentsService recommendations,
     PublicServiceCatalog catalog, ProviderProfileJpaRepository profiles, ServiceCategoryJpaRepository categories) {
  this.recommendations = recommendations;
  this.catalog = catalog;
  this.profiles = profiles;
  this.categories = categories;
 }

 @GetMapping("/recommendations")
 public String index(@RequestParam(required = false) UUID serviceId,
     @RequestParam(required = false) UUID categoryId,
     @RequestParam(required = false) String from,
     @RequestParam(required = false) String to,
     @RequestParam(defaultValue = "47.4979") double latitude,
     @RequestParam(defaultValue = "19.0402") double longitude,
     @RequestParam(defaultValue = "500") double radiusKm, Model model, HttpServletResponse response) {
  model.addAttribute("serviceId", serviceId);
  model.addAttribute("categoryId", categoryId);
  model.addAttribute("from", from);
  model.addAttribute("to", to);
  model.addAttribute("latitude", latitude);
  model.addAttribute("longitude", longitude);
  model.addAttribute("radiusKm", radiusKm);
  model.addAttribute("recommendations", List.of());
  List<ServiceOffering> services = List.of();
  try {
   services = catalog.findForPublishedProviders();
   model.addAttribute("services", services);
   Set<UUID> visibleCategories = services.stream().map(ServiceOffering::getCategoryId)
       .filter(Objects::nonNull).collect(Collectors.toSet());
   model.addAttribute("categories", categories.findAllByOrderByNameAscIdAsc().stream()
       .filter(category -> visibleCategories.contains(category.getId())).toList());
   if (serviceId == null && categoryId == null) return "recommendations/index";
   List<ServiceOffering> selected = services.stream()
       .filter(service -> categoryId != null ? categoryId.equals(service.getCategoryId()) : serviceId.equals(service.getId()))
       .toList();
   if ((serviceId != null && categoryId != null) || selected.isEmpty()) {
    model.addAttribute("errorMessage", "Válasszon egy közzétett szolgáltatást az ajánlások megtekintéséhez.");
    return "recommendations/index";
   }
   OffsetDateTime fromTime = from == null || from.isBlank() ? null : OffsetDateTime.parse(from);
   OffsetDateTime toTime = to == null || to.isBlank() ? null : OffsetDateTime.parse(to);
   List<RecommendationView> results = selected.stream()
       .flatMap(offering -> recommendations.recommend(offering.getId(), latitude, longitude, radiusKm, fromTime, toTime)
       .stream()
       .flatMap(candidate -> profiles.findById(candidate.providerId())
           .filter(provider -> provider.getStatus() == ProviderProfile.Status.PUBLISHED
               && provider.getLatitude() != null && provider.getLongitude() != null
               && Double.compare(provider.getLatitude(), candidate.latitude()) == 0
               && Double.compare(provider.getLongitude(), candidate.longitude()) == 0)
           .map(provider -> new RecommendationView(provider, offering.getId(), offering.getName(), candidate.slotId(),
               candidate.startsAt().toInstant().atZone(ZoneId.of(provider.getTimeZone())), candidate.reason()))
           .stream()))
       .sorted(Comparator.comparingDouble((RecommendationView result) ->
           AppointmentRanker.distanceKm(latitude, longitude, result.provider().getLatitude(), result.provider().getLongitude()))
           .thenComparing(RecommendationView::startsAt))
       .toList();
   model.addAttribute("recommendations", results);
   return "recommendations/index";
  } catch (IllegalArgumentException | DateTimeParseException exception) {
   model.addAttribute("services", services);
   model.addAttribute("errorMessage", "Ellenőrizze a megadott időszakot és keresési feltételeket.");
   return "recommendations/index";
  } catch (DataAccessException exception) {
   log.error("Unable to load appointment recommendations", exception);
   response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
   model.addAttribute("services", services);
   model.addAttribute("errorMessage", "Az ajánlások most nem érhetők el. Próbálja újra később.");
   return "recommendations/index";
  }
 }

 public record RecommendationView(ProviderProfile provider, UUID serviceId, String serviceName, UUID slotId,
     ZonedDateTime startsAt, String reason) {}
}