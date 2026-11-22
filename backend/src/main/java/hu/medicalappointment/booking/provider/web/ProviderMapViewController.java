package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Controller
public class ProviderMapViewController {
 private final ProviderProfileJpaRepository profiles;

 public ProviderMapViewController(ProviderProfileJpaRepository profiles) {
  this.profiles = profiles;
 }

 @GetMapping("/providers/{providerId}/map")
 public String map(@PathVariable UUID providerId, Model model) {
  ProviderProfile provider = profiles.findById(providerId)
      .filter(profile -> profile.getStatus() == ProviderProfile.Status.PUBLISHED)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  model.addAttribute("provider", provider);
  model.addAttribute("hasCoordinates", provider.getLatitude() != null && provider.getLongitude() != null);
  return "providers/map";
 }
}