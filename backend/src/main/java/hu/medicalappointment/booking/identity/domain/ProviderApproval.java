package hu.medicalappointment.booking.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "provider_approval")
public class ProviderApproval {
 @Id private UUID id;
 @Column(name = "user_id", nullable = false) private UUID userId;
 @Enumerated(EnumType.STRING) private Status status;
 @Column(name = "requested_at") private OffsetDateTime requestedAt;
 @Column(name = "decided_at") private OffsetDateTime decidedAt;
 @Column(name = "decided_by") private UUID decidedBy;

 protected ProviderApproval() {}

 public ProviderApproval(UUID userId) {
  this.id = UUID.randomUUID();
  this.userId = userId;
  this.status = Status.PENDING;
  this.requestedAt = OffsetDateTime.now();
 }

 public void decide(Status decision, UUID operatorId) {
  if (status != Status.PENDING || decision == Status.PENDING) throw new IllegalStateException("Invalid approval decision");
  status = decision;
  decidedBy = operatorId;
  decidedAt = OffsetDateTime.now();
 }

 public UUID getId() { return id; }
 public UUID getUserId() { return userId; }
 public Status getStatus() { return status; }
 public OffsetDateTime getRequestedAt() { return requestedAt; }
 public enum Status { PENDING, APPROVED, REJECTED }
}
