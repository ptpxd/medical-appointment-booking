package hu.medicalappointment.booking.provider.infrastructure;

import hu.medicalappointment.booking.provider.domain.ProviderPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProviderPhotoJpaRepository extends JpaRepository<ProviderPhoto, UUID> {
 List<ProviderPhoto> findByProviderProfileIdOrderBySortOrderAscCreatedAtAsc(UUID providerProfileId);

 long countByProviderProfileId(UUID providerProfileId);
}
