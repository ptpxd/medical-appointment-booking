package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.identity.domain.ProviderApproval;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProviderApprovalRepository extends JpaRepository<ProviderApproval, UUID> {
 boolean existsByUserIdAndStatus(UUID userId, ProviderApproval.Status status);
 List<ProviderApproval> findByStatusOrderByRequestedAtAsc(ProviderApproval.Status status);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select a from ProviderApproval a where a.id = :id")
 Optional<ProviderApproval> findForUpdate(@Param("id") UUID id);
}
