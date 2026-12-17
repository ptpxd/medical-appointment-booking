package hu.medicalappointment.booking.review.application;

import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailOutbox;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.review.domain.Review;
import hu.medicalappointment.booking.review.infrastructure.ReviewJpaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hu.medicalappointment.booking.common.application.FieldError;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Vélemények: beküldés (semleges válasz, levél csak jogosultnak), e-mailes megerősítés, nyilvános lekérdezés,
 * szakemberi jelentés és kezelői moderálás.
 */
@Service
public class ReviewService {
 public static final String CONFIRM_EMAIL = "REVIEW_CONFIRM";
 static final int MAX_PENDING_PER_EMAIL = 3;
 static final int CONFIRMATION_HOURS = 48;
 static final int PUBLIC_LIST_SIZE = 20;
 private static final Pattern EMAIL = Pattern.compile("^[^@\\s]{1,64}@[^@\\s]+\\.[^@\\s]+$");

 private final boolean enabled;
 private final EmailLinkSigner links;
 private final ReviewJpaRepository reviews;
 private final ProviderProfileJpaRepository profiles;
 private final EmailOutbox emails;
 private final JdbcTemplate jdbc;

 public ReviewService(@Value("${booking.guest-bookings.enabled:false}") boolean enabled, EmailLinkSigner links,
     ReviewJpaRepository reviews, ProviderProfileJpaRepository profiles, EmailOutbox emails, JdbcTemplate jdbc) {
  this.enabled = enabled;
  this.links = links;
  this.reviews = reviews;
  this.profiles = profiles;
  this.emails = emails;
  this.jdbc = jdbc;
 }

 public boolean isAvailable() { return enabled && links.isConfigured(); }

 /** A válasz a hívó felé mindig ugyanaz; levél csak jogosult e-mail címre megy ki. */
 @Transactional
 public void submit(UUID providerId, String nickname, Integer rating, String body, String email) {
  if (!isAvailable()) throw new UnavailableException();
  String nick = nickname == null ? "" : nickname.strip();
  String text = body == null ? "" : body.strip();
  String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
  var errors = new ArrayList<FieldError>();
  if (nick.length() < 2 || nick.length() > 40) errors.add(new FieldError("nickname", "A becenév 2–40 karakter lehet."));
  if (rating == null || rating < 1 || rating > 5) errors.add(new FieldError("rating", "Válasszon 1 és 5 közötti értékelést."));
  if (text.isEmpty() || text.length() > 2000) errors.add(new FieldError("body", "A vélemény szövege 1–2000 karakter lehet."));
  if (normalized.length() > 254 || !EMAIL.matcher(normalized).matches()) errors.add(new FieldError("email", "Adjon meg érvényes e-mail címet."));
  if (!errors.isEmpty()) throw new InvalidReviewException(errors);
  profiles.findById(providerId).filter(p -> p.getStatus() == ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new InvalidReviewException("Ehhez a szakemberhez most nem írható vélemény."));
  jdbc.query("SELECT pg_advisory_xact_lock(hashtext(?))", rs -> {}, "review:" + normalized);
  if (!isEligible(providerId, normalized)) return;
  if (reviews.countByEmailAndStatus(normalized, Review.Status.PENDING_EMAIL) >= MAX_PENDING_PER_EMAIL) return;
  var review = reviews.save(new Review(UUID.randomUUID(), providerId, normalized, nick, rating, text, OffsetDateTime.now()));
  emails.enqueue(CONFIRM_EMAIL, review.getId(), normalized);
 }

 @Transactional(readOnly = true)
 public Review findForConfirmation(UUID reviewId, String token) {
  if (!links.verify(EmailLinkSigner.Purpose.REVIEW_CONFIRM, reviewId, token)) throw new InvalidLinkException();
  return reviews.findById(reviewId).orElseThrow(InvalidLinkException::new);
 }

 /** Közzététel; ugyanattól az e-mail címtől származó korábbi vélemény ugyanerről a szakemberről törlődik. */
 @Transactional
 public Review confirm(UUID reviewId, String token) {
  if (!links.verify(EmailLinkSigner.Purpose.REVIEW_CONFIRM, reviewId, token)) throw new InvalidLinkException();
  var review = reviews.findForUpdate(reviewId).orElseThrow(InvalidLinkException::new);
  if (review.getStatus() != Review.Status.PENDING_EMAIL) return review;
  OffsetDateTime now = OffsetDateTime.now();
  if (!isAwaitingConfirmation(review, now) || !isEligible(review.getProviderProfileId(), review.getEmail())) {
   throw new ConfirmationFailedException();
  }
  reviews.deleteOthers(review.getProviderProfileId(), review.getEmail(), review.getId(), Review.Status.PENDING_EMAIL);
  reviews.flush();
  review.publish(now);
  return review;
 }

 public static boolean isAwaitingConfirmation(Review review, OffsetDateTime now) {
  return review.getStatus() == Review.Status.PENDING_EMAIL && review.getCreatedAt().plusHours(CONFIRMATION_HOURS).isAfter(now);
 }

 @Transactional(readOnly = true)
 public List<Review> publicReviews(UUID providerId) {
  return reviews.findByProviderProfileIdAndStatusOrderByConfirmedAtDesc(providerId, Review.Status.PUBLISHED,
      PageRequest.of(0, PUBLIC_LIST_SIZE));
 }

 @Transactional(readOnly = true)
 public Map<UUID, RatingView> ratings(Collection<UUID> providerIds) {
  if (providerIds.isEmpty()) return Map.of();
  return reviews.summarize(providerIds).stream().collect(Collectors.toMap(
      ReviewJpaRepository.RatingSummary::getProviderId, s -> new RatingView(s.getAverage(), s.getTotal())));
 }

 @Transactional(readOnly = true)
 public List<Review> providerReviews(UUID providerId) {
  return reviews.findByProviderProfileIdAndStatusInOrderByConfirmedAtDesc(providerId,
      List.of(Review.Status.PUBLISHED, Review.Status.HIDDEN));
 }

 @Transactional
 public void report(UUID providerId, UUID reviewId) {
  var review = reviews.findForUpdate(reviewId).orElseThrow(InvalidLinkException::new);
  if (!review.getProviderProfileId().equals(providerId)) throw new SecurityException("Foreign review");
  review.report(OffsetDateTime.now());
 }

 @Transactional(readOnly = true)
 public List<Review> moderationQueue() {
  return reviews.findForModeration(PageRequest.of(0, 200));
 }

 @Transactional
 public void moderate(UUID reviewId, boolean hide) {
  var review = reviews.findForUpdate(reviewId).orElseThrow(InvalidLinkException::new);
  if (review.getStatus() == Review.Status.PENDING_EMAIL) throw new IllegalStateException("Pending review cannot be moderated");
  if (hide) review.hide(); else review.restore();
 }

 /** Megerősített, már elkezdődött foglalás a szakembernél ezzel az e-mail címmel (vendég vagy fiókos páciens). */
 boolean isEligible(UUID providerId, String email) {
  return Boolean.TRUE.equals(jdbc.queryForObject("""
      SELECT EXISTS (SELECT 1 FROM booking b LEFT JOIN app_user u ON u.id = b.patient_user_id
        WHERE b.provider_profile_id = ? AND b.status = 'CONFIRMED' AND b.starts_at < now()
          AND (b.guest_email = ? OR u.email = ?))
      """, Boolean.class, providerId, email, email));
 }

 /** Átlag egy tizedesre kerekítve (a megjelenítéshez) és darabszám. */
 public record RatingView(double average, long total) {
  public String averageText() { return String.format(Locale.of("hu", "HU"), "%.1f", average); }
 }

 public static class UnavailableException extends RuntimeException {}
 public static class InvalidLinkException extends RuntimeException {}
 public static class ConfirmationFailedException extends RuntimeException {}
 /** Magyar, felhasználónak szóló hibaüzenettel; az üzenet az első mezőhiba szövege. */
 public static class InvalidReviewException extends RuntimeException {
  private final transient List<FieldError> errors;
  public InvalidReviewException(String message) { this(List.of(new FieldError(null, message))); }
  public InvalidReviewException(List<FieldError> errors) {
   super(errors.getFirst().message());
   this.errors = List.copyOf(errors);
  }
  public List<FieldError> getErrors() { return errors; }
 }
}
