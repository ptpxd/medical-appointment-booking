package hu.medicalappointment.booking.booking.infrastructure;

import hu.medicalappointment.booking.booking.domain.Booking;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingJpaRepository extends JpaRepository<Booking, UUID> {
 Optional<Booking> findByPatientUserIdAndIdempotencyKey(UUID patientId, UUID key);
 List<Booking> findByPatientUserId(UUID patientId);

 Optional<Booking> findByGuestEmailAndIdempotencyKey(String guestEmail, UUID key);

 long countByGuestEmailAndStatus(String guestEmail, Booking.Status status);

 List<Booking> findByGuestEmailAndStatusInAndStartsAtAfterOrderByStartsAt(String guestEmail,
     Collection<Booking.Status> statuses, OffsetDateTime after);

 /** Lejárt függő foglalások azonosítói; a zárolás foglalásonként, slot → foglalás sorrendben történik. */
 @Query(value = """
     SELECT id FROM booking WHERE status = 'PENDING_CONFIRMATION' AND confirmation_expires_at <= now()
     ORDER BY confirmation_expires_at LIMIT 50""", nativeQuery = true)
 List<UUID> findExpiredPendingIds();

 @Query("select booking.availabilitySlotId from Booking booking where booking.id = :id")
 Optional<UUID> findSlotId(@Param("id") UUID id);

 /** Szolgáltatói foglaláslista egy oldala: a megadott időpontnál nem korábban kezdődők (a rendezést a Pageable adja). */
 Slice<Booking> findByProviderProfileIdInAndStartsAtGreaterThanEqual(Collection<UUID> profileIds, OffsetDateTime from,
     Pageable page);

 /** Szolgáltatói foglaláslista egy oldala: a megadott időpontnál korábban kezdődők. */
 Slice<Booking> findByProviderProfileIdInAndStartsAtLessThan(Collection<UUID> profileIds, OffsetDateTime before,
     Pageable page);

 /** A szolgáltató foglalásai egy időszakban (kezdés ≥ from, vég ≤ to), kezdés szerint rendezve. */
 List<Booking> findByProviderProfileIdInAndStartsAtGreaterThanEqualAndEndsAtLessThanEqualOrderByStartsAtAscIdAsc(
     Collection<UUID> profileIds, OffsetDateTime from, OffsetDateTime to);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select booking from Booking booking where booking.id = :id")
 Optional<Booking> findForUpdate(@Param("id") UUID id);
}
