package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@Controller
public class ProviderMapViewController {
 private final ProviderProfileJpaRepository profiles;
 public ProviderMapViewController(ProviderProfileJpaRepository profiles){this.profiles=profiles;}

 @GetMapping("/")
 public String search(Model model){
  model.addAttribute("providers", profiles.findByStatus(ProviderProfile.Status.PUBLISHED));
  return "providers/search";
 }

 @GetMapping("/providers/{providerId}/map")
 public String map(@PathVariable UUID providerId, Model model){
  ProviderProfile provider=profiles.findById(providerId).filter(p->p.getStatus()==ProviderProfile.Status.PUBLISHED).orElseThrow();
  model.addAttribute("provider",provider);
  model.addAttribute("hasCoordinates",provider.getLatitude()!=null&&provider.getLongitude()!=null);
  return "providers/map";
 }
}
