package hu.medicalappointment.booking.identity.web;

import hu.medicalappointment.booking.identity.application.PatientRegistrationService;
import hu.medicalappointment.booking.identity.application.PasswordResetTokens;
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
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

@Controller
public class IdentityViewController {
 private final PatientRegistrationService registrations;
 private final Environment environment;
 private final PasswordResetTokens resetTokens;

 public IdentityViewController(PatientRegistrationService registrations, Environment environment, PasswordResetTokens resetTokens) {
  this.registrations = registrations;
  this.environment = environment;
  this.resetTokens = resetTokens;
 }

 @GetMapping("/login")
 public String login(Model model) {
  model.addAttribute("registrationEnabled", registrationEnabled());
  model.addAttribute("resetEnabled", registrationEnabled() && resetTokens.isEnabled());
  return "identity/login";
 }

 @GetMapping("/logout")
 public String logout() {
  return "identity/logout";
 }

 @GetMapping("/register")
 public String registration(Model model) {
  requireProductionAuthentication();
  model.addAttribute("registration", new RegistrationForm("", "", ""));
  return "identity/register";
 }

 @PostMapping("/register")
 public String register(@Valid @ModelAttribute("registration") RegistrationForm form,
     BindingResult errors, Model model) {
  requireProductionAuthentication();
  if (!Objects.equals(form.password(), form.confirmPassword())) errors.reject("passwordMismatch", "A két jelszó nem egyezik.");
  if (errors.hasErrors()) return "identity/register";
  try {
   registrations.register(form.email(), form.password());
  } catch (IllegalArgumentException exception) {
   errors.reject("invalidPassword", exception.getMessage());
   return "identity/register";
  }
  model.addAttribute("submitted", true);
  return "identity/register";
 }

 private boolean registrationEnabled() {
  return !environment.acceptsProfiles(Profiles.of("dev"));
 }

 private void requireProductionAuthentication() {
  if (!registrationEnabled()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
 }

 public record RegistrationForm(
     @NotBlank @Email @Size(max = 320) String email,
     @NotBlank @Size(min = 12, max = 72) String password,
     @NotBlank String confirmPassword) {}
}
