package hu.medicalappointment.booking.provider.infrastructure;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProviderProfileJpaRepository extends JpaRepository<ProviderProfile, UUID> {
 List<ProviderProfile> findByStatus(ProviderProfile.Status status);
 List<ProviderProfile> findByOwnerUserId(UUID ownerUserId);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select profile from ProviderProfile profile where profile.id = :id")
 Optional<ProviderProfile> findForUpdate(@Param("id") UUID id);
}
