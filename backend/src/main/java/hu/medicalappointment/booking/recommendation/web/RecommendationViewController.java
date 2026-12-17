package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import jakarta.servlet.http.HttpServletResponse;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.recommendation.application.NearbyRecommendations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
public class RecommendationViewController {
 private static final Logger log = LoggerFactory.getLogger(RecommendationViewController.class);
 private final NearbyRecommendations nearby;
 private final PublicServiceCatalog catalog;
 private final ServiceCategoryJpaRepository categories;

 public RecommendationViewController(NearbyRecommendations nearby, PublicServiceCatalog catalog,
     ServiceCategoryJpaRepository categories) {
  this.nearby = nearby;
  this.catalog = catalog;
  this.categories = categories;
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
   try {
    model.addAttribute("recommendations", nearby.findByProvider(selectedCategory, settlement, from, to, radiusKm));
   } catch (NearbyRecommendations.InvalidQueryException exception) {
    model.addAttribute("errorMessage", exception.getMessage());
    return "recommendations/index";
   }
   model.addAttribute("searched", true);
   return "recommendations/index";
  } catch (DataAccessException exception) {
   log.error("Unable to load appointment recommendations", exception);
   response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
   model.addAttribute("services", services);
   model.addAttribute("errorMessage", "Az ajánlások most nem érhetők el. Próbálja újra később.");
   return "recommendations/index";
  }
 }
}
