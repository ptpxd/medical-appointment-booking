package hu.medicalappointment.booking.review.domain;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Szakemberről írt vélemény. Az e-mail cím csak a megerősítéshez és a jogosultsághoz kell, soha nem nyilvános. */
@Entity
@Table(name = "review")
public class Review {
 @Id private UUID id;
 @Column(name = "provider_profile_id", nullable = false) private UUID providerProfileId;
 @Column(nullable = false) private String email;
 @Column(nullable = false) private String nickname;
 @Column(nullable = false) private short rating;
 @Column(nullable = false) private String body;
 @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
 @Column(name = "reported_at") private OffsetDateTime reportedAt;
 @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
 @Column(name = "confirmed_at") private OffsetDateTime confirmedAt;

 protected Review() {}

 public Review(UUID id, UUID providerProfileId, String email, String nickname, int rating, String body, OffsetDateTime now) {
  this.id = id;
  this.providerProfileId = providerProfileId;
  this.email = email;
  this.nickname = nickname;
  this.rating = (short) rating;
  this.body = body;
  this.status = Status.PENDING_EMAIL;
  this.createdAt = now;
 }

 public void publish(OffsetDateTime at) { status = Status.PUBLISHED; confirmedAt = at; }
 public void hide() { status = Status.HIDDEN; }
 public void restore() { status = Status.PUBLISHED; reportedAt = null; }
 public void report(OffsetDateTime at) { if (reportedAt == null) reportedAt = at; }

 public UUID getId() { return id; }
 public UUID getProviderProfileId() { return providerProfileId; }
 public String getEmail() { return email; }
 public String getNickname() { return nickname; }
 public int getRating() { return rating; }
 public String getBody() { return body; }
 public Status getStatus() { return status; }
 public OffsetDateTime getReportedAt() { return reportedAt; }
 public OffsetDateTime getCreatedAt() { return createdAt; }
 public OffsetDateTime getConfirmedAt() { return confirmedAt; }

 public enum Status {
  PENDING_EMAIL("Megerősítésre vár"), PUBLISHED("Közzétéve"), HIDDEN("Elrejtve");
  private final String label;
  Status(String label) { this.label = label; }
  public String getLabel() { return label; }
 }
}
