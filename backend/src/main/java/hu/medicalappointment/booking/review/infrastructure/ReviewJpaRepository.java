package hu.medicalappointment.booking.review.infrastructure;

import hu.medicalappointment.booking.review.domain.Review;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReviewJpaRepository extends JpaRepository<Review, UUID> {
 List<Review> findByProviderProfileIdAndStatusOrderByConfirmedAtDesc(UUID providerProfileId, Review.Status status, Pageable page);

 List<Review> findByProviderProfileIdAndStatusInOrderByConfirmedAtDesc(UUID providerProfileId, Collection<Review.Status> statuses);

 long countByEmailAndStatus(String email, Review.Status status);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select r from Review r where r.id = :id")
 Optional<Review> findForUpdate(@Param("id") UUID id);

 @Modifying
 @Query("delete from Review r where r.providerProfileId = :provider and r.email = :email and r.status <> :pending and r.id <> :keep")
 int deleteOthers(@Param("provider") UUID provider, @Param("email") String email, @Param("keep") UUID keep,
     @Param("pending") Review.Status pending);

 @Modifying
 @Query("delete from Review r where r.status = :pending and r.createdAt < :before")
 int deletePendingBefore(@Param("pending") Review.Status pending, @Param("before") OffsetDateTime before);

 /** Közzétett vélemények átlaga és száma szakemberenként. */
 @Query("""
     select r.providerProfileId as providerId, avg(r.rating) as average, count(r) as total
     from Review r where r.status = hu.medicalappointment.booking.review.domain.Review.Status.PUBLISHED
       and r.providerProfileId in :providers
     group by r.providerProfileId""")
 List<RatingSummary> summarize(@Param("providers") Collection<UUID> providers);

 /** Jelentettek elöl, aztán a legfrissebbek; a függő véleményeket a kezelő nem látja. */
 @Query("""
     select r from Review r where r.status <> hu.medicalappointment.booking.review.domain.Review.Status.PENDING_EMAIL
     order by case when r.reportedAt is null then 1 else 0 end, r.confirmedAt desc""")
 List<Review> findForModeration(Pageable page);

 interface RatingSummary {
  UUID getProviderId();
  Double getAverage();
  Long getTotal();
 }
}
