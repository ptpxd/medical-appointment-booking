package hu.medicalappointment.booking.catalog.infrastructure;

import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ServiceOfferingJpaRepository extends JpaRepository<ServiceOffering, UUID> {
 List<ServiceOffering> findByProviderProfileId(UUID providerId);
 List<ServiceOffering> findByProviderProfileIdInAndStatus(Collection<UUID> providerIds, ServiceOffering.Status status);
}