package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import jakarta.servlet.http.HttpServletResponse;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.application.RecommendAppointmentsService;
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
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Controller
public class RecommendationViewController {
 private static final Logger log = LoggerFactory.getLogger(RecommendationViewController.class);
 private final RecommendAppointmentsService recommendations;
 private final PublicServiceCatalog catalog;
 private final ProviderProfileJpaRepository profiles;

 public RecommendationViewController(RecommendAppointmentsService recommendations,
     PublicServiceCatalog catalog, ProviderProfileJpaRepository profiles) {
  this.recommendations = recommendations;
  this.catalog = catalog;
  this.profiles = profiles;
 }

 @GetMapping("/recommendations")
 public String index(@RequestParam(required = false) UUID serviceId,
     @RequestParam(required = false) OffsetDateTime from,
     @RequestParam(required = false) OffsetDateTime to,
     @RequestParam(defaultValue = "47.4979") double latitude,
     @RequestParam(defaultValue = "19.0402") double longitude,
     @RequestParam(defaultValue = "500") double radiusKm, Model model, HttpServletResponse response) {
  model.addAttribute("serviceId", serviceId);
  model.addAttribute("recommendations", List.of());
  List<ServiceOffering> services = List.of();
  try {
   services = catalog.findForPublishedProviders();
   model.addAttribute("services", services);
   if (serviceId == null) return "recommendations/index";
   if (services.stream().noneMatch(service -> service.getId().equals(serviceId))) {
    model.addAttribute("errorMessage", "Válasszon egy közzétett szolgáltatást az ajánlások megtekintéséhez.");
    return "recommendations/index";
   }
   List<RecommendationView> results = recommendations.recommend(serviceId, latitude, longitude, radiusKm, from, to)
       .stream()
       .flatMap(candidate -> profiles.findById(candidate.providerId())
           .filter(provider -> provider.getStatus() == ProviderProfile.Status.PUBLISHED)
           .map(provider -> new RecommendationView(provider, candidate.slotId(),
               candidate.startsAt().toInstant().atZone(ZoneId.of(provider.getTimeZone())), candidate.reason()))
           .stream())
       .toList();
   model.addAttribute("recommendations", results);
   return "recommendations/index";
  } catch (IllegalArgumentException exception) {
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

 public record RecommendationView(ProviderProfile provider, UUID slotId, ZonedDateTime startsAt, String reason) {}
}