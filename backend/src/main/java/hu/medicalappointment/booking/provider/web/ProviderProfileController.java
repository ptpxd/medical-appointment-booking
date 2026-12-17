package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.application.ManageProviderProfileService;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

/**
 * A saját szolgáltatói profil gépi felülete. A mentés a portállal azonos szabályokkal történik (településlista,
 * utcacím, opcionális pontos hely legfeljebb 25 km-re a településtől); időzónát és szabad címet nem fogad.
 */
@RestController
@RequestMapping("/api/provider/profile")
public class ProviderProfileController {
 private final ProviderProfileJpaRepository profiles;
 private final UserJpaRepository users;
 private final ManageProviderProfileService manager;

 public ProviderProfileController(ProviderProfileJpaRepository profiles, UserJpaRepository users,
     ManageProviderProfileService manager) {
  this.profiles = profiles;
  this.users = users;
  this.manager = manager;
 }

 record Input(String displayName, String description, String publicContact, String settlement, String streetAddress,
     Double latitude, Double longitude) {}

 @PutMapping
 public ProviderProfile update(@RequestBody Input input, Principal principal) {
  var owner = users.findByEmail(principal.getName()).orElseThrow();
  return manager.saveDetails(owner, new ManageProviderProfileService.ProfileDetails(input.displayName(),
      input.description(), input.publicContact(), input.settlement(), input.streetAddress(), input.latitude(),
      input.longitude()));
 }

 @PostMapping("/publish")
 public ProviderProfile publish(Principal principal) {
  var owner = users.findByEmail(principal.getName()).orElseThrow();
  var profile = profiles.findByOwnerUserId(owner.getId()).stream().findFirst()
      .orElseThrow(() -> new EntityNotFoundException("Profile not found"));
  return manager.publish(owner, profile.getId());
 }
}
