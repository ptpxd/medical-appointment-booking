package hu.medicalappointment.booking.review.application;

import hu.medicalappointment.booking.review.domain.Review;
import hu.medicalappointment.booking.review.infrastructure.ReviewJpaRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

/** A 48 órán belül meg nem erősített vélemények törlése. */
@Component
@ConditionalOnProperty(name = "booking.guest-bookings.enabled", havingValue = "true")
public class ReviewCleanup {
 private final ReviewJpaRepository reviews;

 public ReviewCleanup(ReviewJpaRepository reviews) {
  this.reviews = reviews;
 }

 @Scheduled(fixedDelayString = "${booking.reviews.cleanup-delay-ms:3600000}",
     initialDelayString = "${booking.reviews.cleanup-initial-delay-ms:60000}")
 @Transactional
 public void removeExpiredPending() {
  reviews.deletePendingBefore(Review.Status.PENDING_EMAIL, OffsetDateTime.now().minusHours(ReviewService.CONFIRMATION_HOURS));
 }
}
