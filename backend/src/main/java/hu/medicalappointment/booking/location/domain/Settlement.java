package hu.medicalappointment.booking.location.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Magyar település egy irányítószámmal; a koordináta a település középpontja (GeoNames). */
@Entity
@Table(name = "settlement")
public class Settlement {
 @Id private Integer id;
 @Column(name = "postal_code", nullable = false) private String postalCode;
 @Column(nullable = false) private String name;
 @Column(nullable = false) private String county;
 @Column(nullable = false) private double latitude;
 @Column(nullable = false) private double longitude;

 protected Settlement() {}

 public Settlement(Integer id, String postalCode, String name, String county, double latitude, double longitude) {
  this.id = id;
  this.postalCode = postalCode;
  this.name = name;
  this.county = county;
  this.latitude = latitude;
  this.longitude = longitude;
 }

 public Integer getId() { return id; }
 public String getPostalCode() { return postalCode; }
 public String getName() { return name; }
 public String getCounty() { return county; }
 public double getLatitude() { return latitude; }
 public double getLongitude() { return longitude; }

 /** Az űrlapokon használt, egyértelmű megjelölés, például „7675 Kővágótöttös”. */
 public String getLabel() { return postalCode + " " + name; }
}
