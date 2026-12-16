package hu.medicalappointment.booking.catalog.domain;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="service_offering")
public class ServiceOffering {
 @Id private UUID id;
 @Column(name="provider_profile_id") private UUID providerProfileId;
 @Column(name="category_id",nullable=false) private UUID categoryId;
 private String name;
 private String description;
 @Column(name="duration_minutes") private Integer durationMinutes;
 @Enumerated(EnumType.STRING) private Status status;
 protected ServiceOffering(){}
 public ServiceOffering(UUID id,UUID providerProfileId,String name,Integer durationMinutes){this.id=id;this.providerProfileId=providerProfileId;this.name=name;this.durationMinutes=durationMinutes;this.status=Status.ACTIVE;}
 public UUID getId(){return id;} public UUID getProviderProfileId(){return providerProfileId;} public String getName(){return name;} public String getDescription(){return description;} public Integer getDurationMinutes(){return durationMinutes;} public Status getStatus(){return status;} public void setName(String name){this.name=name;} public void setDescription(String description){this.description=description;} public void setDurationMinutes(Integer durationMinutes){this.durationMinutes=durationMinutes;} public enum Status{ACTIVE,INACTIVE}
 public UUID getCategoryId(){return categoryId;} public void setCategoryId(UUID categoryId){this.categoryId=categoryId;}
 public void setStatus(Status status){this.status=status;}
}