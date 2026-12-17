package hu.medicalappointment.booking.provider.application;

import hu.medicalappointment.booking.common.application.ProviderOfferChanged;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.GeoDistance;
import hu.medicalappointment.booking.location.domain.Settlement;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

@Service
public class ManageProviderProfileService {
 /** A térképen megjelölt pontos hely legfeljebb ennyire lehet a kiválasztott település középpontjától (spec 011). */
 public static final double MAX_PIN_DISTANCE_KM = 25;
 private final ProviderProfileJpaRepository profiles;
 private final SettlementDirectory settlements;
 private final ApplicationEventPublisher events;

 public ManageProviderProfileService(ProviderProfileJpaRepository profiles, SettlementDirectory settlements,
     ApplicationEventPublisher events) {
  this.profiles = profiles;
  this.settlements = settlements;
  this.events = events;
 }

 /** A szolgáltató által megadott profiladatok (portál és gépi felület közös bemenete). */
 public record ProfileDetails(String displayName, String description, String publicContact, String settlement,
     String streetAddress, Double latitude, Double longitude) {}

 /**
  * A saját profil mentése a településlista alapján: a cím a településből és az utcacímből képződik, a koordináta a
  * település középpontja („nem pontos”), vagy – ha a szolgáltató megjelölte – a megadott pont, legfeljebb
  * {@value #MAX_PIN_DISTANCE_KM} km-re a településtől („pontos”). Az időzóna nem módosítható.
  *
  * @throws IllegalArgumentException ismeretlen település, hiányos vagy túl távoli jelölő, érvénytelen mező esetén
  */
 @Transactional
 public ProviderProfile saveDetails(User owner, ProfileDetails details) {
  var existing = profiles.findByOwnerUserId(owner.getId()).stream().findFirst();
  // A bemenet külön példányba kerül: a save(...) innen másol a tárolt profilba (egy kezelt példány módosítása a
  // másolás közben elveszítené a települést).
  ProviderProfile profile = new ProviderProfile(existing.map(ProviderProfile::getId).orElseGet(UUID::randomUUID),
      owner.getId());
  String timeZone = existing.map(ProviderProfile::getTimeZone).orElse(profile.getTimeZone());
  Settlement settlement = settlements.resolve(details.settlement());
  String street = details.streetAddress() == null ? "" : details.streetAddress().strip();
  String address = street.isEmpty() ? settlement.getLabel() : settlement.getLabel() + ", " + street;
  if ((details.latitude() == null) != (details.longitude() == null)) {
   throw new IllegalArgumentException("A pontos helyhez a szélességet és a hosszúságot is meg kell adni.");
  }
  boolean pinned = details.latitude() != null;
  if (pinned && !(Double.isFinite(details.latitude()) && Double.isFinite(details.longitude())
      && GeoDistance.km(settlement.getLatitude(), settlement.getLongitude(), details.latitude(), details.longitude())
          <= MAX_PIN_DISTANCE_KM)) {
   throw new IllegalArgumentException("A megjelölt hely túl messze van a kiválasztott településtől (legfeljebb "
       + (int) MAX_PIN_DISTANCE_KM + " km). Jelölje meg újra a rendelő helyét, vagy törölje a jelölőt.");
  }
  profile.update(details.displayName(), details.description(), details.publicContact(), address,
      settlement.getLatitude(), settlement.getLongitude(), timeZone);
  profile.locate(settlement.getId(), street.isEmpty() ? null : street, address,
      settlement.getLatitude(), settlement.getLongitude());
  if (pinned) profile.pinpoint(details.latitude(), details.longitude());
  return save(owner, profile);
 }

 @Transactional
 public ProviderProfile save(User owner,ProviderProfile profile){
  if(!Objects.equals(owner.getId(),profile.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  validate(profile);
  var existing = profiles.findForUpdate(profile.getId());
  if (existing.isEmpty()) {
   var created = profiles.save(profile);
   events.publishEvent(new ProviderOfferChanged(created.getId()));
   return created;
  }
  var stored = existing.get();
  if (!Objects.equals(owner.getId(), stored.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  stored.update(profile.getDisplayName(), profile.getDescription(), profile.getPublicContact(), profile.getAddress(),
      profile.getLatitude(), profile.getLongitude(), profile.getTimeZone());
  if (profile.getSettlementId() != null) {
   stored.locate(profile.getSettlementId(), profile.getStreetAddress(), profile.getAddress(),
       profile.getLatitude(), profile.getLongitude());
  }
  // A térképen megjelölt pontos helyet (spec 011) a locate(...) törölné, ezért utána állítjuk vissza.
  if (profile.isLocationPrecise()) stored.pinpoint(profile.getLatitude(), profile.getLongitude());
  events.publishEvent(new ProviderOfferChanged(stored.getId()));
  return stored;
 }

 @Transactional
 public ProviderProfile publish(User owner,UUID profileId){
  var p=profiles.findForUpdate(profileId).orElseThrow();
  if(!Objects.equals(owner.getId(),p.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  if(p.getDisplayName()==null||p.getAddress()==null) throw new IncompleteProfileException();
  validate(p); p.publish();
  events.publishEvent(new ProviderOfferChanged(p.getId()));
  return profiles.save(p);
 }

 @Transactional
 public void suspend(User owner, UUID profileId) {
  var profile = profiles.findForUpdate(profileId).orElseThrow();
  if (!Objects.equals(owner.getId(), profile.getOwnerUserId())) throw new SecurityException("Profile owner mismatch");
  profile.suspend();
  events.publishEvent(new ProviderOfferChanged(profileId));
 }

 public void validate(ProviderProfile p){
  if(p.getDisplayName()==null||p.getDisplayName().isBlank()||p.getDisplayName().length()>160) throw new IllegalArgumentException("A név kötelező, legfeljebb 160 karakter.");
  if(p.getDescription()!=null&&p.getDescription().length()>4000) throw new IllegalArgumentException("A bemutatkozás legfeljebb 4000 karakter lehet.");
  if(p.getPublicContact()!=null&&p.getPublicContact().length()>240) throw new IllegalArgumentException("A nyilvános kapcsolat legfeljebb 240 karakter lehet.");
  if(p.getAddress()==null||p.getAddress().isBlank()||p.getAddress().length()>500) throw new IllegalArgumentException("A cím kötelező, legfeljebb 500 karakter.");
  if(p.getStreetAddress()!=null&&p.getStreetAddress().length()>300) throw new IllegalArgumentException("Az utcacím legfeljebb 300 karakter lehet.");
  if(p.getLatitude()!=null&&(!Double.isFinite(p.getLatitude())||p.getLatitude()<-90||p.getLatitude()>90)) throw new IllegalArgumentException("Érvénytelen szélességi koordináta.");
  if(p.getLongitude()!=null&&(!Double.isFinite(p.getLongitude())||p.getLongitude()<-180||p.getLongitude()>180)) throw new IllegalArgumentException("Érvénytelen hosszúsági koordináta.");
  if(p.getTimeZone()==null||p.getTimeZone().isBlank()) throw new IllegalArgumentException("Az időzóna kötelező.");
  try{ZoneId.of(p.getTimeZone());}catch(Exception e){throw new IllegalArgumentException("Érvénytelen időzóna.");}
 }

 public static class IncompleteProfileException extends IllegalStateException {
  public IncompleteProfileException() { super("Közzététel előtt mentse a profilt névvel és címmel."); }
 }
}