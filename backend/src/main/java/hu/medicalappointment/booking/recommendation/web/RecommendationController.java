package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.recommendation.application.NearbyRecommendations;
import hu.medicalappointment.booking.recommendation.application.RecommendAppointmentsService;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {
 private final RecommendAppointmentsService service;
 private final NearbyRecommendations nearby;

 public RecommendationController(RecommendAppointmentsService service, NearbyRecommendations nearby) {
  this.service = service;
  this.nearby = nearby;
 }

 /** Koordinátás ajánlás egy szolgáltatásra (gépi ügyfeleknek, spec 001). */
 @GetMapping
 public List<AppointmentRanker.Candidate> recommend(@RequestParam UUID serviceId,
     @RequestParam(required = false) OffsetDateTime from, @RequestParam(required = false) OffsetDateTime to,
     @RequestParam(defaultValue = "47.4979") double latitude, @RequestParam(defaultValue = "19.0402") double longitude,
     @RequestParam(defaultValue = "500") double radiusKm) {
  return service.recommend(serviceId, latitude, longitude, radiusKm, from, to);
 }

 public record NearbyRecommendation(UUID providerId, String providerName, String address, UUID serviceId,
     String serviceName, UUID slotId, OffsetDateTime startsAt, BigDecimal distanceKm) {}

 /** A weboldallal azonos ajánlás kategória, település és naptári időszak (yyyy-MM-dd) alapján. */
 @GetMapping("/nearby")
 public List<NearbyRecommendation> nearby(@RequestParam(required = false) UUID categoryId,
     @RequestParam(required = false) String settlement, @RequestParam(required = false) String from,
     @RequestParam(required = false) String to) {
  return nearby.find(categoryId, settlement, from, to, 500).stream()
      .map(result -> new NearbyRecommendation(result.provider().getId(), result.provider().getDisplayName(),
          result.provider().getAddress(), result.serviceId(), result.serviceName(), result.slotId(),
          result.startsAt().toOffsetDateTime(),
          BigDecimal.valueOf(result.distanceKm()).setScale(1, RoundingMode.HALF_UP)))
      .toList();
 }
}
