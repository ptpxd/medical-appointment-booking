package hu.medicalappointment.booking.identity.web;

import hu.medicalappointment.booking.identity.application.PasswordResetService;
import hu.medicalappointment.booking.identity.application.PasswordResetTokens;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;
import java.util.UUID;

@Controller
public class PasswordResetController {
 private final PasswordResetService reset;
 private final PasswordResetTokens tokens;
 private final Environment environment;

 public PasswordResetController(PasswordResetService reset, PasswordResetTokens tokens, Environment environment) {
  this.reset = reset;
  this.tokens = tokens;
  this.environment = environment;
 }

 @GetMapping("/password/reset")
 public String requestPage(Model model, HttpServletResponse response) {
  prepare(response);
  model.addAttribute("resetRequest", new ResetRequest(""));
  return "identity/reset-request";
 }

 @PostMapping("/password/reset")
 public String request(@Valid @ModelAttribute("resetRequest") ResetRequest form, BindingResult errors,
     Model model, HttpServletResponse response) {
  prepare(response);
  if (errors.hasErrors()) return "identity/reset-request";
  reset.request(form.email());
  model.addAttribute("submitted", true);
  return "identity/reset-request";
 }

 @GetMapping("/password/reset/form")
 public String form(@RequestParam UUID id, @RequestParam String token, Model model, HttpServletResponse response) {
  prepare(response);
  model.addAttribute("resetForm", new ResetForm(id, token, "", ""));
  return "identity/reset-form";
 }

 @PostMapping("/password/reset/form")
 public String complete(@Valid @ModelAttribute("resetForm") ResetForm form, BindingResult errors,
     Model model, HttpServletResponse response) {
  prepare(response);
  if (!Objects.equals(form.password(), form.confirmPassword())) errors.reject("mismatch");
  if (errors.hasErrors()) return "identity/reset-form";
  if (!reset.complete(form.id(), form.token(), form.password())) {
   errors.reject("invalidToken");
   return "identity/reset-form";
  }
  model.addAttribute("completed", true);
  return "identity/reset-form";
 }

 private void prepare(HttpServletResponse response) {
  response.setHeader("Cache-Control", "no-store");
  response.setHeader("Referrer-Policy", "no-referrer");
  if (environment.acceptsProfiles(Profiles.of("dev"))) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  try {
   tokens.validateConfiguration();
  } catch (IllegalStateException exception) {
   throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Password reset is unavailable", exception);
  }
 }

 public record ResetRequest(@NotBlank @Email @Size(max = 320) String email) {}
 public record ResetForm(UUID id, @NotBlank String token, @NotBlank @Size(min = 12, max = 72) String password,
     @NotBlank String confirmPassword) {}
}
