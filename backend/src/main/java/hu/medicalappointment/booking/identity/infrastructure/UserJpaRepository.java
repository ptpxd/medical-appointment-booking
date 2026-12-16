package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.identity.domain.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserJpaRepository extends JpaRepository<User, UUID> {
 Optional<User> findByEmail(String email);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select u from User u where u.id = :id")
 Optional<User> findForUpdate(@Param("id") UUID id);
}
