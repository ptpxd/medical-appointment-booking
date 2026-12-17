package hu.medicalappointment.booking.provider.domain;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="provider_profile")
public class ProviderProfile {
 @Id private UUID id;
 @Column(name="owner_user_id") private UUID ownerUserId;
 @Column(name="display_name") private String displayName;
 private String description;
 @Column(name="public_contact") private String publicContact;
 private String address;
 private Double latitude;
 private Double longitude;
 @Column(name="time_zone") private String timeZone;
 @Column(name="settlement_id") private Integer settlementId;
 @Column(name="street_address") private String streetAddress;
 /** Igaz, ha a koordinátát a szolgáltató a térképen jelölte meg (vagy gépi ügyfél adta meg); hamis, ha a település középpontja. */
 @Column(name="location_precise") private boolean locationPrecise;
 @Enumerated(EnumType.STRING) private Status status;
 protected ProviderProfile(){}
 public ProviderProfile(UUID id,UUID ownerUserId){this.id=id;this.ownerUserId=ownerUserId;this.timeZone="Europe/Budapest";this.status=Status.DRAFT;}
 /** Teljes adatfrissítés kézzel megadott címmel és koordinátával (REST API); a településhivatkozás törlődik. */
 public void update(String displayName,String description,String publicContact,String address,Double latitude,Double longitude,String timeZone){this.displayName=displayName;this.description=description;this.publicContact=publicContact;this.address=address;this.latitude=latitude;this.longitude=longitude;this.timeZone=timeZone;this.settlementId=null;this.streetAddress=null;this.locationPrecise=latitude!=null&&longitude!=null;}
 /** Települési hely: a megjelenített cím a településből és az utcacímből, a koordináta a település középpontja (nem pontos). */
 public void locate(Integer settlementId,String streetAddress,String address,double latitude,double longitude){this.settlementId=settlementId;this.streetAddress=streetAddress;this.address=address;this.latitude=latitude;this.longitude=longitude;this.locationPrecise=false;}
 /** A szolgáltató által a térképen megjelölt pontos hely (a település és a cím változatlan). */
 public void pinpoint(double latitude,double longitude){if(!Double.isFinite(latitude)||!Double.isFinite(longitude)||latitude<-90||latitude>90||longitude<-180||longitude>180)throw new IllegalArgumentException("Érvénytelen koordináta.");this.latitude=latitude;this.longitude=longitude;this.locationPrecise=true;}
 @JsonIgnore public boolean isLocationPrecise(){return locationPrecise;}
 public UUID getId(){return id;} @JsonIgnore public UUID getOwnerUserId(){return ownerUserId;} public String getDisplayName(){return displayName;} public String getDescription(){return description;} public String getPublicContact(){return publicContact;} public String getAddress(){return address;} public Double getLatitude(){return latitude;} public Double getLongitude(){return longitude;} public String getTimeZone(){return timeZone;} @JsonIgnore public Integer getSettlementId(){return settlementId;} @JsonIgnore public String getStreetAddress(){return streetAddress;} public Status getStatus(){return status;} public void publish(){this.status=Status.PUBLISHED;} public void suspend(){this.status=Status.SUSPENDED;} public enum Status{DRAFT,PUBLISHED,SUSPENDED}
}
