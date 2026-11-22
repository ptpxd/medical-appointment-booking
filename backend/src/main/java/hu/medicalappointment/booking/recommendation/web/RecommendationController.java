package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.recommendation.application.RecommendAppointmentsService;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {
 private final RecommendAppointmentsService service;
 public RecommendationController(RecommendAppointmentsService service){this.service=service;}

 @GetMapping
 public List<AppointmentRanker.Candidate> recommend(@RequestParam UUID serviceId,
  @RequestParam(required=false)OffsetDateTime from,@RequestParam(required=false)OffsetDateTime to,
  @RequestParam(defaultValue="47.4979")double latitude,@RequestParam(defaultValue="19.0402")double longitude,
  @RequestParam(defaultValue="500")double radiusKm){
  return service.recommend(serviceId,latitude,longitude,radiusKm,from,to);
 }
}