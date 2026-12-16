package hu.medicalappointment.booking.provider.application;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

@Service
public class ManageProviderProfileService {
 private final ProviderProfileJpaRepository profiles;
 public ManageProviderProfileService(ProviderProfileJpaRepository profiles){this.profiles=profiles;}

 @Transactional
 public ProviderProfile save(User owner,ProviderProfile profile){
  if(!Objects.equals(owner.getId(),profile.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  validate(profile);
  var existing = profiles.findForUpdate(profile.getId());
  if (existing.isEmpty()) return profiles.save(profile);
  var stored = existing.get();
  if (!Objects.equals(owner.getId(), stored.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  stored.update(profile.getDisplayName(), profile.getDescription(), profile.getPublicContact(), profile.getAddress(),
      profile.getLatitude(), profile.getLongitude(), profile.getTimeZone());
  return stored;
 }

 @Transactional
 public ProviderProfile publish(User owner,UUID profileId){
  var p=profiles.findForUpdate(profileId).orElseThrow();
  if(!Objects.equals(owner.getId(),p.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  if(p.getDisplayName()==null||p.getAddress()==null) throw new IncompleteProfileException();
  validate(p); p.publish(); return profiles.save(p);
 }

 @Transactional
 public void suspend(User owner, UUID profileId) {
  var profile = profiles.findForUpdate(profileId).orElseThrow();
  if (!Objects.equals(owner.getId(), profile.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  profile.suspend();
 }

 public void validate(ProviderProfile p){
  if(p.getDisplayName()==null||p.getDisplayName().isBlank()||p.getDisplayName().length()>160) throw new IllegalArgumentException("displayName must be 1-160 characters");
  if(p.getDescription()!=null&&p.getDescription().length()>4000) throw new IllegalArgumentException("description must be at most 4000 characters");
  if(p.getPublicContact()!=null&&p.getPublicContact().length()>240) throw new IllegalArgumentException("publicContact must be at most 240 characters");
  if(p.getAddress()==null||p.getAddress().isBlank()||p.getAddress().length()>500) throw new IllegalArgumentException("address must be 1-500 characters");
  if(p.getLatitude()!=null&&(!Double.isFinite(p.getLatitude())||p.getLatitude()<-90||p.getLatitude()>90)) throw new IllegalArgumentException("Invalid latitude");
  if(p.getLongitude()!=null&&(!Double.isFinite(p.getLongitude())||p.getLongitude()<-180||p.getLongitude()>180)) throw new IllegalArgumentException("Invalid longitude");
  if(p.getTimeZone()==null||p.getTimeZone().isBlank()) throw new IllegalArgumentException("timeZone required");
  try{ZoneId.of(p.getTimeZone());}catch(Exception e){throw new IllegalArgumentException("Invalid IANA timeZone");}
 }

 public static class IncompleteProfileException extends IllegalStateException {
  public IncompleteProfileException() { super("Complete profile required"); }
 }
}