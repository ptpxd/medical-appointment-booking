package hu.medicalappointment.booking.availability.web;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.web.bind.annotation.*;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/providers/{providerId}/availability")
public class PublicAvailabilityController {
 private final AvailabilitySlotJpaRepository slots;
 private final ProviderProfileJpaRepository profiles;
 public PublicAvailabilityController(AvailabilitySlotJpaRepository slots,ProviderProfileJpaRepository profiles){this.slots=slots;this.profiles=profiles;}

 record AvailabilityResponse(UUID id,UUID serviceId,ZonedDateTime localStartsAt,ZonedDateTime localEndsAt,String providerTimeZone,String status){}

 @GetMapping
 public List<AvailabilityResponse> list(@PathVariable UUID providerId,@RequestParam UUID serviceId){
  var profile=profiles.findById(providerId).orElseThrow();
  ZoneId zone=ZoneId.of(profile.getTimeZone());
  return slots.findByProviderProfileIdAndServiceIdAndStatus(providerId,serviceId,AvailabilitySlot.Status.OPEN).stream()
   .map(s->new AvailabilityResponse(s.getId(),s.getServiceId(),s.getStartsAt().atZoneSameInstant(zone),s.getEndsAt().atZoneSameInstant(zone),zone.getId(),s.getStatus().name())).toList();
 }
}