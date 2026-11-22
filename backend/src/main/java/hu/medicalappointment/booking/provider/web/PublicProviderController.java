package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@RestController
@RequestMapping("/api/providers")
public class PublicProviderController {
 private final ProviderProfileJpaRepository profiles;
 public PublicProviderController(ProviderProfileJpaRepository profiles){this.profiles=profiles;}
 @GetMapping public List<ProviderProfile> search(){return profiles.findByStatus(ProviderProfile.Status.PUBLISHED);}
 @GetMapping("/{id}") public ProviderProfile get(@PathVariable UUID id){return profiles.findById(id).filter(p->p.getStatus()==ProviderProfile.Status.PUBLISHED).orElseThrow(() -> new NoSuchElementException("Provider not found"));}
}