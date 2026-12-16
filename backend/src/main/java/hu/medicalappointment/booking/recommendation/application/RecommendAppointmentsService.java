package hu.medicalappointment.booking.recommendation.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class RecommendAppointmentsService {
 private final AvailabilitySlotJpaRepository slots;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;

 public RecommendAppointmentsService(AvailabilitySlotJpaRepository slots,ProviderProfileJpaRepository profiles,
     ServiceOfferingJpaRepository services){this.slots=slots;this.profiles=profiles;this.services=services;}

 @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
 public List<AppointmentRanker.Candidate> recommend(UUID serviceId,double latitude,double longitude,double radiusKm,OffsetDateTime from,OffsetDateTime to){
  if(serviceId==null || !Double.isFinite(latitude) || latitude < -90 || latitude > 90
      || !Double.isFinite(longitude) || longitude < -180 || longitude > 180
      || !Double.isFinite(radiusKm) || radiusKm < 1 || radiusKm > 500) throw new IllegalArgumentException("Invalid search criteria");
  var candidates=new ArrayList<AppointmentRanker.Candidate>();
  var now=OffsetDateTime.now();
  var lower=from==null?now:from;
  var upper=to==null?now.plusYears(1):to;
  if(!lower.isBefore(upper)) throw new IllegalArgumentException("from must precede to");

  var offering=services.findById(serviceId).filter(service -> service.getStatus()==ServiceOffering.Status.ACTIVE);
  if(offering.isEmpty()) return candidates;
  var owner=profiles.findById(offering.get().getProviderProfileId())
      .filter(profile -> profile.getStatus()==ProviderProfile.Status.PUBLISHED);
  if(owner.isEmpty()) return candidates;
  ProviderProfile profile=owner.get();
  if(profile.getLatitude()==null||profile.getLongitude()==null) return candidates;
  double distance=AppointmentRanker.distanceKm(latitude,longitude,profile.getLatitude(),profile.getLongitude());
  if(distance>radiusKm) return candidates;
  for(AvailabilitySlot slot:slots.findAvailableInWindow(profile.getId(),serviceId,
      AvailabilitySlot.Status.OPEN,lower,upper,now)){
   candidates.add(new AppointmentRanker.Candidate(profile.getId(),profile.getLatitude(),profile.getLongitude(),slot.getId(),Timestamp.from(slot.getStartsAt().toInstant()),"Távolság: "+String.format(java.util.Locale.ROOT,"%.1f",distance)+" km; soron következő nyitott időpont"));
  }
  return new AppointmentRanker().rank(candidates,latitude,longitude);
 }
}