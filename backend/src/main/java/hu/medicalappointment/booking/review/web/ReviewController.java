package hu.medicalappointment.booking.review.web;

import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.review.application.ReviewService;
import hu.medicalappointment.booking.review.domain.Review;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Nyilvános vélemény-beküldés és e-mailes megerősítés. */
@Controller
public class ReviewController {
 private final ReviewService reviews;
 private final ProviderProfileJpaRepository profiles;

 public ReviewController(ReviewService reviews, ProviderProfileJpaRepository profiles) {
  this.reviews = reviews;
  this.profiles = profiles;
 }

 @PostMapping("/providers/{providerId}/reviews")
 public String submit(@PathVariable UUID providerId, @RequestParam(required = false) String nickname,
     @RequestParam(required = false) Integer rating, @RequestParam(required = false) String body,
     @RequestParam(required = false) String email, RedirectAttributes redirect) {
  try {
   reviews.submit(providerId, nickname, rating, body, email);
   return "redirect:/reviews/submitted";
  } catch (ReviewService.InvalidReviewException exception) {
   redirect.addFlashAttribute("reviewError", exception.getMessage());
  } catch (ReviewService.UnavailableException exception) {
   redirect.addFlashAttribute("reviewError", "Vélemény most nem küldhető.");
  }
  redirect.addFlashAttribute("reviewNickname", nickname);
  redirect.addFlashAttribute("reviewRating", rating);
  redirect.addFlashAttribute("reviewBody", body);
  redirect.addFlashAttribute("reviewEmail", email);
  return "redirect:/providers/" + providerId + "#reviews";
 }

 @GetMapping("/reviews/submitted")
 public String submitted() {
  return "reviews/submitted";
 }

 @GetMapping("/reviews/confirm")
 public String confirmPage(@RequestParam UUID id, @RequestParam String token, Model model) {
  Review review = withLink(() -> reviews.findForConfirmation(id, token));
  model.addAttribute("review", review);
  model.addAttribute("provider", profiles.findById(review.getProviderProfileId()).orElseThrow(
      () -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
  model.addAttribute("token", token);
  model.addAttribute("pending", ReviewService.isAwaitingConfirmation(review, OffsetDateTime.now()));
  return "reviews/confirm";
 }

 @PostMapping("/reviews/confirm")
 public String confirm(@RequestParam UUID id, @RequestParam String token, RedirectAttributes redirect) {
  try {
   Review review = withLink(() -> reviews.confirm(id, token));
   redirect.addFlashAttribute("successMessage", "Köszönjük! A véleménye megjelent.");
   return "redirect:/providers/" + review.getProviderProfileId() + "#reviews";
  } catch (ReviewService.ConfirmationFailedException exception) {
   redirect.addFlashAttribute("errorMessage", "A vélemény már nem erősíthető meg: a 48 órás határidő lejárt.");
   return "redirect:/reviews/confirm?id=" + id + "&token=" + token;
  }
 }

 private Review withLink(java.util.function.Supplier<Review> action) {
  try {
   return action.get();
  } catch (ReviewService.InvalidLinkException exception) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
 }
}
