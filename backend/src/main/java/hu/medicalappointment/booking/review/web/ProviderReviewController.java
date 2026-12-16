package hu.medicalappointment.booking.review.web;

import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.review.application.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.UUID;

/** A szakember a saját véleményeit látja, és jelentheti a nem megfelelőt. */
@Controller
public class ProviderReviewController {
 private final ReviewService reviews;
 private final UserJpaRepository users;
 private final ProviderProfileJpaRepository profiles;

 public ProviderReviewController(ReviewService reviews, UserJpaRepository users, ProviderProfileJpaRepository profiles) {
  this.reviews = reviews;
  this.users = users;
  this.profiles = profiles;
 }

 @GetMapping("/provider/reviews")
 public String list(Principal principal, Model model) {
  model.addAttribute("reviews", reviews.providerReviews(ownProfile(principal).getId()));
  return "provider/reviews";
 }

 @PostMapping("/provider/reviews/{reviewId}/report")
 public String report(@PathVariable UUID reviewId, Principal principal, RedirectAttributes redirect) {
  try {
   reviews.report(ownProfile(principal).getId(), reviewId);
  } catch (SecurityException exception) {
   throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  } catch (ReviewService.InvalidLinkException exception) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
  redirect.addFlashAttribute("successMessage", "A jelentést továbbítottuk a kezelőnek.");
  return "redirect:/provider/reviews";
 }

 private ProviderProfile ownProfile(Principal principal) {
  var owner = users.findByEmail(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  return profiles.findByOwnerUserId(owner.getId()).stream().findFirst()
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Előbb hozza létre a szolgáltatói profilját."));
 }
}
