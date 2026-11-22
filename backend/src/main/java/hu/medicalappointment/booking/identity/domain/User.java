package hu.medicalappointment.booking.identity.domain;

import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="app_user")
public class User {
 @Id private UUID id;
 @Column(nullable=false,unique=true) private String email;
 @Column(name="password_hash",nullable=false) private String passwordHash;
 @Enumerated(EnumType.STRING) @Column(nullable=false) private Role role;
 @Enumerated(EnumType.STRING) @Column(nullable=false) private Status status;
 protected User(){};
 public User(UUID id,String email,String passwordHash,Role role){this.id=id;this.email=email;this.passwordHash=passwordHash;this.role=role;this.status=Status.ACTIVE;} 
 public UUID getId(){return id;} public String getEmail(){return email;} public Role getRole(){return role;} public Status getStatus(){return status;} public void setEmail(String email){this.email=email;} public void setPasswordHash(String passwordHash){this.passwordHash=passwordHash;}
 public enum Role{PATIENT,PROVIDER} public enum Status{ACTIVE,DISABLED}
}
