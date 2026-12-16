package hu.medicalappointment.booking.identity.application;

import hu.medicalappointment.booking.identity.domain.ProviderApproval;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.ProviderApprovalRepository;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ProviderApprovalService {
 private final UserJpaRepository users;
 private final ProviderApprovalRepository approvals;

 public ProviderApprovalService(UserJpaRepository users, ProviderApprovalRepository approvals) {
  this.users = users;
  this.approvals = approvals;
 }

 @Transactional
 public void request(UUID userId) {
  User user = users.findForUpdate(userId).orElseThrow(() -> new IllegalArgumentException("Felhasználó nem található."));
  if (user.getStatus() != User.Status.ACTIVE || user.getRole() != User.Role.PATIENT) {
   throw new IllegalStateException("Csak aktív páciens kérhet szolgáltatói jogosultságot.");
  }
  if (approvals.existsByUserIdAndStatus(userId, ProviderApproval.Status.PENDING)) {
   throw new IllegalStateException("Már van elbírálásra váró kérelme.");
  }
  approvals.save(new ProviderApproval(userId));
 }

 @Transactional(readOnly = true)
 public List<ApprovalView> pending() {
  return approvals.findByStatusOrderByRequestedAtAsc(ProviderApproval.Status.PENDING).stream()
      .map(approval -> new ApprovalView(approval.getId(),
          users.findById(approval.getUserId()).orElseThrow().getEmail(), approval.getRequestedAt()))
      .toList();
 }

 @Transactional
 public void decide(UUID approvalId, UUID operatorId, boolean approve) {
  ProviderApproval snapshot = approvals.findById(approvalId)
      .orElseThrow(() -> new IllegalArgumentException("Kérelem nem található."));
  User user = users.findForUpdate(snapshot.getUserId()).orElseThrow();
  ProviderApproval approval = approvals.findForUpdate(approvalId).orElseThrow();
  User operator = users.findById(operatorId).orElseThrow();
  if (operator.getStatus() != User.Status.ACTIVE || operator.getRole() != User.Role.OPERATOR) {
   throw new SecurityException("Operator access required");
  }
  if (approval.getStatus() != ProviderApproval.Status.PENDING
      || user.getStatus() != User.Status.ACTIVE || user.getRole() != User.Role.PATIENT) {
   throw new IllegalStateException("A kérelem már nem bírálható el.");
  }
  approval.decide(approve ? ProviderApproval.Status.APPROVED : ProviderApproval.Status.REJECTED, operatorId);
  if (approve) user.setRole(User.Role.PROVIDER);
 }

 public record ApprovalView(UUID id, String email, java.time.OffsetDateTime requestedAt) {}
}
