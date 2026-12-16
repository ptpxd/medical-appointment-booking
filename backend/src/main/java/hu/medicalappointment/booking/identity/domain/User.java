package hu.medicalappointment.booking.identity.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="app_user")
public class User {
 @Id private UUID id;
 @Column(nullable=false,unique=true) private String email;
 @Column(name="password_hash",nullable=false) private String passwordHash;
 @Enumerated(EnumType.STRING) @Column(nullable=false) private Role role;
 @Enumerated(EnumType.STRING) @Column(nullable=false) private Status status;
 @Column(name="auth_version",nullable=false) private long authVersion;
 protected User(){};
 public User(UUID id,String email,String passwordHash,Role role){this.id=id;this.email=email;this.passwordHash=passwordHash;this.role=role;this.status=Status.ACTIVE;} 
 public UUID getId(){return id;} public String getEmail(){return email;} @JsonIgnore public String getPasswordHash(){return passwordHash;} public Role getRole(){return role;} public Status getStatus(){return status;} public void setEmail(String email){this.email=email;} public void setPasswordHash(String passwordHash){this.passwordHash=passwordHash;}
 public void setRole(Role role){this.role=role;}
 public long getAuthVersion(){return authVersion;} public void incrementAuthVersion(){authVersion++;}
 public enum Role{PATIENT,PROVIDER,OPERATOR} public enum Status{ACTIVE,DISABLED}
}
