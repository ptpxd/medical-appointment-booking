package hu.medicalappointment.booking.review.web;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.review.application.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Kezelői moderálás: elrejtés és visszaállítás, a jelentett vélemények elöl. */
@Controller
public class OperatorReviewController {
 private final ReviewService reviews;
 private final ProviderProfileJpaRepository profiles;

 public OperatorReviewController(ReviewService reviews, ProviderProfileJpaRepository profiles) {
  this.reviews = reviews;
  this.profiles = profiles;
 }

 @GetMapping("/operator/reviews")
 public String list(Model model) {
  var queue = reviews.moderationQueue();
  Map<UUID, String> providerNames = profiles.findAllById(queue.stream().map(r -> r.getProviderProfileId()).distinct().toList())
      .stream().collect(Collectors.toMap(ProviderProfile::getId,
          p -> p.getDisplayName() == null ? "" : p.getDisplayName(), (a, b) -> a));
  model.addAttribute("reviews", queue);
  model.addAttribute("providerNames", providerNames);
  return "operator/reviews";
 }

 @PostMapping("/operator/reviews/{reviewId}")
 public String moderate(@PathVariable UUID reviewId, @RequestParam String action, RedirectAttributes redirect) {
  if (!action.equals("hide") && !action.equals("restore")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  try {
   reviews.moderate(reviewId, action.equals("hide"));
  } catch (ReviewService.InvalidLinkException | IllegalStateException exception) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
  redirect.addFlashAttribute("successMessage", action.equals("hide") ? "A véleményt elrejtettük." : "A véleményt visszaállítottuk.");
  return "redirect:/operator/reviews";
 }
}
