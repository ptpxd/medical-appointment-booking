package hu.medicalappointment.booking.identity.web;

import hu.medicalappointment.booking.identity.application.ProviderApprovalService;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.UUID;

@Controller
public class ProviderApprovalController {
 private final ProviderApprovalService approvals;
 private final UserJpaRepository users;

 public ProviderApprovalController(ProviderApprovalService approvals, UserJpaRepository users) {
  this.approvals = approvals;
  this.users = users;
 }

 @GetMapping("/provider-approval")
 public String requestPage() {
  return "identity/provider-approval";
 }

 @PostMapping("/provider-approval")
 public String request(Principal principal, RedirectAttributes redirect) {
  try {
   approvals.request(userId(principal));
   redirect.addFlashAttribute("successMessage", "A kérelmet rögzítettük, kezelői elbírálás következik.");
  } catch (IllegalStateException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/provider-approval";
 }

 @GetMapping("/operator/provider-approvals")
 public String pending(Model model) {
  model.addAttribute("approvals", approvals.pending());
  return "identity/provider-approvals";
 }

 @PostMapping("/operator/provider-approvals/{id}")
 public String decide(@PathVariable UUID id, @RequestParam String decision, Principal principal,
     RedirectAttributes redirect) {
  if (!decision.equals("approve") && !decision.equals("reject")) {
   throw new IllegalArgumentException("Invalid approval decision");
  }
  try {
   approvals.decide(id, userId(principal), decision.equals("approve"));
   redirect.addFlashAttribute("successMessage", "A döntést rögzítettük.");
  } catch (IllegalArgumentException | IllegalStateException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  }
  return "redirect:/operator/provider-approvals";
 }

 private UUID userId(Principal principal) {
  return users.findByEmail(principal.getName()).orElseThrow().getId();
 }
}
