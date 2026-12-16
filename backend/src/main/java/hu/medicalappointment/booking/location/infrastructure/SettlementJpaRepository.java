package hu.medicalappointment.booking.location.infrastructure;

import hu.medicalappointment.booking.location.domain.Settlement;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SettlementJpaRepository extends JpaRepository<Settlement, Integer> {
 @Query("select s from Settlement s where s.postalCode = :postalCode and lower(s.name) = lower(:name)")
 Optional<Settlement> findByPostalCodeAndName(@Param("postalCode") String postalCode, @Param("name") String name);

 @Query("select s from Settlement s where lower(s.name) = lower(:name) order by s.postalCode")
 List<Settlement> findByName(@Param("name") String name);

 @Query("""
     select s from Settlement s
     where lower(s.name) like lower(concat(:prefix, '%')) or s.postalCode like concat(:prefix, '%')
     order by length(s.name), s.name, s.postalCode""")
 List<Settlement> search(@Param("prefix") String prefix, Pageable page);
}
