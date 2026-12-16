package hu.medicalappointment.booking.catalog.web;

import hu.medicalappointment.booking.catalog.application.ManageServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/provider/services")
public class ProviderServiceController {
 private final ManageServiceCatalog catalog;
 private final UserJpaRepository users;

 public ProviderServiceController(ManageServiceCatalog catalog, UserJpaRepository users) {
  this.catalog = catalog;
  this.users = users;
 }

 record Input(UUID profileId, String name, String description, Integer durationMinutes, UUID categoryId) {}

 @PostMapping
 public ResponseEntity<ServiceOffering> create(@RequestBody Input input, Principal principal) {
  var owner = users.findByEmail(principal.getName()).orElseThrow();
  return ResponseEntity.status(HttpStatus.CREATED).body(catalog.create(owner.getId(), input.profileId(),
      input.name(), input.description(), input.durationMinutes(), input.categoryId()));
 }
}