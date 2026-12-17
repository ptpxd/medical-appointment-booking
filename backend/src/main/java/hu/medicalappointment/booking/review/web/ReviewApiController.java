package hu.medicalappointment.booking.review.web;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.review.application.ReviewService;
import hu.medicalappointment.booking.review.domain.Review;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Vélemények a mobilkliensnek: nyilvános lista és átlag, beküldés és e-mailes megerősítés (a webbel azonos szabályok). */
@RestController
public class ReviewApiController {
 private static final ZoneId ZONE = ZoneId.of("Europe/Budapest");
 private final ReviewService reviews;
 private final ProviderProfileJpaRepository profiles;

 public ReviewApiController(ReviewService reviews, ProviderProfileJpaRepository profiles) {
  this.reviews = reviews;
  this.profiles = profiles;
 }

 /** A nyilvános adat: becenév, csillag, szöveg, megjelenés ideje; az e-mail cím soha. */
 public record PublicReview(String nickname, int rating, String body, OffsetDateTime publishedAt) {}

 public record ReviewList(BigDecimal average, long total, List<PublicReview> reviews) {}

 public record ReviewSubmission(String nickname, Integer rating, String body, String email) {}

 public record ConfirmedReview(UUID providerId, Review.Status status) {}

 @GetMapping("/api/providers/{providerId}/reviews")
 public ReviewList list(@PathVariable UUID providerId) {
  requirePublished(providerId);
  var rating = reviews.ratings(List.of(providerId)).get(providerId);
  var items = reviews.publicReviews(providerId).stream()
      .map(review -> new PublicReview(review.getNickname(), review.getRating(), review.getBody(),
          review.getConfirmedAt().atZoneSameInstant(ZONE).toOffsetDateTime()))
      .toList();
  if (rating == null || rating.total() == 0) return new ReviewList(null, 0, items);
  return new ReviewList(BigDecimal.valueOf(rating.average()).setScale(1, RoundingMode.HALF_UP), rating.total(), items);
 }

 /** A válasz mindig ugyanaz: nem derül ki belőle, hogy az e-mail cím jogosult-e véleményre. */
 @PostMapping("/api/providers/{providerId}/reviews")
 public ResponseEntity<Void> submit(@PathVariable UUID providerId, @RequestBody ReviewSubmission submission) {
  reviews.submit(providerId, submission.nickname(), submission.rating(), submission.body(), submission.email());
  return ResponseEntity.accepted().build();
 }

 @PostMapping("/api/reviews/{reviewId}/confirm")
 public ConfirmedReview confirm(@PathVariable UUID reviewId, @RequestHeader("X-Link-Token") String token) {
  Review review = reviews.confirm(reviewId, token);
  return new ConfirmedReview(review.getProviderProfileId(), review.getStatus());
 }

 private void requirePublished(UUID providerId) {
  profiles.findById(providerId).filter(profile -> profile.getStatus() == ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
 }
}
