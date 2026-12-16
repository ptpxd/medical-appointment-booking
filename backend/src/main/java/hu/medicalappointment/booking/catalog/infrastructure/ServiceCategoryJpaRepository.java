package hu.medicalappointment.booking.catalog.infrastructure;

import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ServiceCategoryJpaRepository extends JpaRepository<ServiceCategory, UUID> {
 List<ServiceCategory> findAllByOrderByNameAscIdAsc();

 List<ServiceCategory> findByPredefinedTrueOrderByNameAsc();
}
