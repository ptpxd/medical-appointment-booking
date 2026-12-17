package hu.medicalappointment.booking.review.infrastructure;

import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailMessageRenderer;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.review.application.ReviewService;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
public class ReviewEmailRenderer implements EmailMessageRenderer {
 private final ReviewJpaRepository reviews;
 private final ProviderProfileJpaRepository profiles;
 private final EmailLinkSigner links;

 public ReviewEmailRenderer(ReviewJpaRepository reviews, ProviderProfileJpaRepository profiles, EmailLinkSigner links) {
  this.reviews = reviews;
  this.profiles = profiles;
  this.links = links;
 }

 @Override
 public Set<String> kinds() { return Set.of(ReviewService.CONFIRM_EMAIL); }

 @Override
 public Optional<EmailMessage> render(String kind, UUID referenceId, String recipientEmail) {
  return reviews.findById(referenceId)
      .filter(review -> ReviewService.isAwaitingConfirmation(review, OffsetDateTime.now()))
      .map(review -> new EmailMessage("Erősítse meg véleményét", """
          Köszönjük, hogy véleményt írt!

          Szakember: %s
          Becenév: %s
          Értékelés: %d/5

          A vélemény csak megerősítés után jelenik meg (csak a becenévvel). 48 órán belül erősítse meg itt:
          %s

          Ha nem Ön írta, hagyja figyelmen kívül ezt a levelet.
          """.formatted(profiles.findById(review.getProviderProfileId()).map(p -> p.getDisplayName()).orElse(""),
          review.getNickname(), review.getRating(),
          links.linkWithApp("/reviews/confirm", EmailLinkSigner.Purpose.REVIEW_CONFIRM, review.getId()))));
 }
}
