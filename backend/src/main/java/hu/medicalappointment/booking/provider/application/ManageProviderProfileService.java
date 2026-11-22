package hu.medicalappointment.booking.provider.application;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

@Service
public class ManageProviderProfileService {
 private final ProviderProfileJpaRepository profiles;
 public ManageProviderProfileService(ProviderProfileJpaRepository profiles){this.profiles=profiles;}

 public ProviderProfile save(User owner,ProviderProfile profile){
  if(!Objects.equals(owner.getId(),profile.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  validate(profile); return profiles.save(profile);
 }

 public ProviderProfile publish(User owner,UUID profileId){
  var p=profiles.findById(profileId).orElseThrow();
  if(!Objects.equals(owner.getId(),p.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  if(p.getDisplayName()==null||p.getAddress()==null) throw new IllegalStateException("Complete profile required");
  validate(p); p.publish(); return profiles.save(p);
 }

 public void validate(ProviderProfile p){
  if(p.getDisplayName()==null||p.getDisplayName().isBlank()||p.getDisplayName().length()>160) throw new IllegalArgumentException("displayName must be 1-160 characters");
  if(p.getDescription()!=null&&p.getDescription().length()>4000) throw new IllegalArgumentException("description must be at most 4000 characters");
  if(p.getPublicContact()!=null&&p.getPublicContact().length()>240) throw new IllegalArgumentException("publicContact must be at most 240 characters");
  if(p.getAddress()==null||p.getAddress().isBlank()||p.getAddress().length()>500) throw new IllegalArgumentException("address must be 1-500 characters");
  if(p.getLatitude()!=null&&(p.getLatitude()<-90||p.getLatitude()>90)) throw new IllegalArgumentException("Invalid latitude");
  if(p.getLongitude()!=null&&(p.getLongitude()<-180||p.getLongitude()>180)) throw new IllegalArgumentException("Invalid longitude");
  if(p.getTimeZone()==null||p.getTimeZone().isBlank()) throw new IllegalArgumentException("timeZone required");
  try{ZoneId.of(p.getTimeZone());}catch(Exception e){throw new IllegalArgumentException("Invalid IANA timeZone");}
 }
}