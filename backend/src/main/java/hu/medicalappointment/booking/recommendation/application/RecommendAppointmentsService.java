package hu.medicalappointment.booking.recommendation.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class RecommendAppointmentsService {
 private final AvailabilitySlotJpaRepository slots;
 private final ProviderProfileJpaRepository profiles;

 public RecommendAppointmentsService(AvailabilitySlotJpaRepository slots,ProviderProfileJpaRepository profiles){this.slots=slots;this.profiles=profiles;}

 public List<AppointmentRanker.Candidate> recommend(UUID serviceId,double latitude,double longitude,double radiusKm,OffsetDateTime from,OffsetDateTime to){
  var candidates=new ArrayList<AppointmentRanker.Candidate>();
  var lower=from==null?OffsetDateTime.now():from;
  var upper=to==null?OffsetDateTime.now().plusYears(1):to;
  if(lower.isAfter(upper)) throw new IllegalArgumentException("from must precede to");

  for(ProviderProfile profile:profiles.findByStatus(ProviderProfile.Status.PUBLISHED)){
   if(profile.getLatitude()==null||profile.getLongitude()==null) continue;
   double distance=AppointmentRanker.distanceKm(latitude,longitude,profile.getLatitude(),profile.getLongitude());
   if(distance>radiusKm) continue;
   for(AvailabilitySlot slot:slots.findAll()){
    if(slot.getStatus()==AvailabilitySlot.Status.OPEN && slot.getServiceId().equals(serviceId)
      && !slot.getStartsAt().isBefore(lower) && !slot.getEndsAt().isAfter(upper)
      && slot.getStartsAt().isAfter(OffsetDateTime.now())){
     candidates.add(new AppointmentRanker.Candidate(profile.getId(),profile.getLatitude(),profile.getLongitude(),slot.getId(),Timestamp.from(slot.getStartsAt().toInstant()),"Távolság: "+String.format(java.util.Locale.ROOT,"%.1f",distance)+" km; soron következő nyitott időpont"));
    }
   }
  }
  return new AppointmentRanker().rank(candidates,latitude,longitude);
 }
}