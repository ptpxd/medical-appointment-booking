package hu.medicalappointment.booking.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "service_category")
public class ServiceCategory {
 @Id private UUID id;
 @Column(nullable = false) private String name;
 @Column(nullable = false) private boolean predefined;

 protected ServiceCategory() {}

 public ServiceCategory(UUID id, String name) {
  this.id = id;
  this.name = name;
 }

 public UUID getId() { return id; }
 public String getName() { return name; }
 public boolean isPredefined() { return predefined; }
}
