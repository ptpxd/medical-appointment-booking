package hu.medicalappointment.booking.availability.web;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/providers/{providerId}/availability")
public class PublicAvailabilityController {
 private final AvailabilitySlotJpaRepository slots;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;
 public PublicAvailabilityController(AvailabilitySlotJpaRepository slots,ProviderProfileJpaRepository profiles,
     ServiceOfferingJpaRepository services){this.slots=slots;this.profiles=profiles;this.services=services;}

 record AvailabilityResponse(UUID id,UUID serviceId,ZonedDateTime localStartsAt,ZonedDateTime localEndsAt,String providerTimeZone,String status){}

 @GetMapping
 public List<AvailabilityResponse> list(@PathVariable UUID providerId,@RequestParam UUID serviceId,
     @RequestParam(required=false) OffsetDateTime from,@RequestParam(required=false) OffsetDateTime to){
  if(from!=null && to!=null && !from.isBefore(to)) throw new IllegalArgumentException("from must precede to");
  var profile=profiles.findById(providerId).filter(p -> p.getStatus()==ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  services.findById(serviceId)
      .filter(s -> s.getProviderProfileId().equals(providerId) && s.getStatus()==ServiceOffering.Status.ACTIVE)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  ZoneId zone=ZoneId.of(profile.getTimeZone());
  OffsetDateTime now=OffsetDateTime.now();
  return slots.findByProviderProfileIdAndServiceIdAndStatus(providerId,serviceId,AvailabilitySlot.Status.OPEN).stream()
   .filter(s -> s.getStartsAt().isAfter(now) && (from==null || !s.getStartsAt().isBefore(from))
       && (to==null || !s.getEndsAt().isAfter(to)))
   .map(s->new AvailabilityResponse(s.getId(),s.getServiceId(),s.getStartsAt().atZoneSameInstant(zone),s.getEndsAt().atZoneSameInstant(zone),zone.getId(),s.getStatus().name())).toList();
 }
}