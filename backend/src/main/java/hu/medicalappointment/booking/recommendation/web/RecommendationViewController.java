package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import jakarta.servlet.http.HttpServletResponse;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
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

import java.time.LocalDate;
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
 static final ZoneId SEARCH_ZONE = ZoneId.of("Europe/Budapest");
 static final int MAX_WINDOW_DAYS = 366;
 private static final Logger log = LoggerFactory.getLogger(RecommendationViewController.class);
 private final RecommendAppointmentsService recommendations;
 private final PublicServiceCatalog catalog;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceCategoryJpaRepository categories;
 private final SettlementDirectory settlements;

 public RecommendationViewController(RecommendAppointmentsService recommendations,
     PublicServiceCatalog catalog, ProviderProfileJpaRepository profiles, ServiceCategoryJpaRepository categories,
     SettlementDirectory settlements) {
  this.recommendations = recommendations;
  this.catalog = catalog;
  this.profiles = profiles;
  this.categories = categories;
  this.settlements = settlements;
 }

 /**
  * HTML-es ajánlókeresés. Keresés csak az űrlapból küldött ({@code search} paraméteres) kérésre indul;
  * a szolgáltatói oldalról érkező {@code serviceId} csak előválasztja a kategóriát. Az időszak naptári
  * napokban értendő: a kezdőnap 0:00-tól a zárónap végéig, magyarországi idő szerint.
  */
 @GetMapping("/recommendations")
 public String index(@RequestParam(required = false) UUID serviceId,
     @RequestParam(required = false) UUID categoryId,
     @RequestParam(required = false) String from,
     @RequestParam(required = false) String to,
     @RequestParam(required = false) String search,
     @RequestParam(required = false) String settlement,
     @RequestParam(defaultValue = "500") double radiusKm, Model model, HttpServletResponse response) {
  model.addAttribute("searched", false);
  model.addAttribute("categoryId", categoryId);
  model.addAttribute("from", from);
  model.addAttribute("to", to);
  model.addAttribute("settlement", settlement);
  model.addAttribute("radiusKm", (int) radiusKm);
  model.addAttribute("recommendations", List.of());
  List<ServiceOffering> services = List.of();
  try {
   services = catalog.findForPublishedProviders();
   model.addAttribute("services", services);
   Set<UUID> visibleCategories = services.stream().map(ServiceOffering::getCategoryId)
       .filter(Objects::nonNull).collect(Collectors.toSet());
   model.addAttribute("categories", categories.findAllByOrderByNameAscIdAsc().stream()
       .filter(category -> visibleCategories.contains(category.getId())).toList());
   UUID selectedCategory = categoryId != null ? categoryId : services.stream()
       .filter(service -> service.getId().equals(serviceId)).map(ServiceOffering::getCategoryId)
       .findFirst().orElse(null);
   model.addAttribute("categoryId", selectedCategory);
   if (search == null) return "recommendations/index";
   List<ServiceOffering> selected = selectedCategory == null ? List.of() : services.stream()
       .filter(service -> selectedCategory.equals(service.getCategoryId())).toList();
   if (selected.isEmpty()) {
    model.addAttribute("errorMessage", "Válasszon egy ellátáskategóriát az ajánlások megtekintéséhez.");
    return "recommendations/index";
   }
   Settlement origin;
   try {
    origin = settlements.resolve(settlement);
   } catch (IllegalArgumentException exception) {
    model.addAttribute("errorMessage", exception.getMessage());
    return "recommendations/index";
   }
   double latitude = origin.getLatitude();
   double longitude = origin.getLongitude();
   OffsetDateTime fromTime = startOfDay(from);
   OffsetDateTime toTime = endOfDay(to);
   if (fromTime != null && toTime != null
       && (!fromTime.isBefore(toTime) || fromTime.plusDays(MAX_WINDOW_DAYS).isBefore(toTime))) {
    throw new IllegalArgumentException("Invalid date window");
   }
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
   model.addAttribute("searched", true);
   return "recommendations/index";
  } catch (IllegalArgumentException | DateTimeParseException exception) {
   model.addAttribute("services", services);
   model.addAttribute("errorMessage",
       "Ellenőrizze az időszakot: a záró nap nem lehet a kezdő nap előtt, és legfeljebb egy év választható.");
   return "recommendations/index";
  } catch (DataAccessException exception) {
   log.error("Unable to load appointment recommendations", exception);
   response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
   model.addAttribute("services", services);
   model.addAttribute("errorMessage", "Az ajánlások most nem érhetők el. Próbálja újra később.");
   return "recommendations/index";
  }
 }

 static OffsetDateTime startOfDay(String date) {
  if (date == null || date.isBlank()) return null;
  return LocalDate.parse(date).atStartOfDay(SEARCH_ZONE).toOffsetDateTime();
 }

 static OffsetDateTime endOfDay(String date) {
  if (date == null || date.isBlank()) return null;
  return LocalDate.parse(date).plusDays(1).atStartOfDay(SEARCH_ZONE).toOffsetDateTime();
 }

 public record RecommendationView(ProviderProfile provider, UUID serviceId, String serviceName, UUID slotId,
     ZonedDateTime startsAt, String reason) {}
}
