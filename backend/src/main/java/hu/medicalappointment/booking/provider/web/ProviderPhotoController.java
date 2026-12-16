package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.application.ManageProviderPhotos;
import hu.medicalappointment.booking.provider.domain.ProviderPhoto;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.PhotoStorage;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.Principal;
import java.time.Duration;
import java.util.UUID;

/** Rendelőfotók: a szakember feltölti és kezeli, a nyilvános oldal közzétett profilnál kiszolgálja. */
@Controller
public class ProviderPhotoController {
 private final ManageProviderPhotos photos;
 private final PhotoStorage storage;
 private final ProviderProfileJpaRepository profiles;
 private final UserJpaRepository users;

 public ProviderPhotoController(ManageProviderPhotos photos, PhotoStorage storage, ProviderProfileJpaRepository profiles,
     UserJpaRepository users) {
  this.photos = photos;
  this.storage = storage;
  this.profiles = profiles;
  this.users = users;
 }

 @GetMapping("/provider/photos")
 public String list(Principal principal, Model model) {
  ProviderProfile profile = ownProfile(principal);
  model.addAttribute("photos", photos.list(profile.getId()));
  model.addAttribute("maxPhotos", ManageProviderPhotos.MAX_PHOTOS);
  return "provider/photos";
 }

 @PostMapping("/provider/photos")
 public String upload(@RequestParam(required = false) MultipartFile file, @RequestParam(required = false) String caption,
     Principal principal, RedirectAttributes redirect) {
  ProviderProfile profile = ownProfile(principal);
  try {
   photos.upload(profile.getId(), file == null ? null : file.getBytes(), caption);
   redirect.addFlashAttribute("successMessage", "A kép feltöltése sikerült.");
  } catch (ManageProviderPhotos.InvalidPhotoException exception) {
   redirect.addFlashAttribute("errorMessage", exception.getMessage());
  } catch (IOException | UncheckedIOException exception) {
   redirect.addFlashAttribute("errorMessage", "A képet most nem sikerült elmenteni. Próbálja újra később.");
  }
  return "redirect:/provider/photos";
 }

 @PostMapping("/provider/photos/{photoId}/delete")
 public String delete(@PathVariable UUID photoId, Principal principal, RedirectAttributes redirect) {
  try {
   photos.delete(ownProfile(principal).getId(), photoId);
  } catch (ManageProviderPhotos.PhotoNotFoundException exception) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
  redirect.addFlashAttribute("successMessage", "A képet töröltük.");
  return "redirect:/provider/photos";
 }

 @PostMapping("/provider/photos/{photoId}/move")
 public String move(@PathVariable UUID photoId, @RequestParam String direction, Principal principal) {
  if (!direction.equals("up") && !direction.equals("down")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  try {
   photos.move(ownProfile(principal).getId(), photoId, direction.equals("up"));
  } catch (ManageProviderPhotos.PhotoNotFoundException exception) {
   throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
  return "redirect:/provider/photos";
 }

 /** Előnézet a szakembernek, a profil közzétételétől függetlenül. */
 @GetMapping("/provider/photos/{photoId}/image")
 public ResponseEntity<Resource> preview(@PathVariable UUID photoId, Principal principal) {
  return serve(photos.find(ownProfile(principal).getId(), photoId).orElse(null), CacheControl.noStore());
 }

 @GetMapping("/providers/{providerId}/photos/{photoId}")
 public ResponseEntity<Resource> publicPhoto(@PathVariable UUID providerId, @PathVariable UUID photoId) {
  boolean published = profiles.findById(providerId).map(p -> p.getStatus() == ProviderProfile.Status.PUBLISHED).orElse(false);
  return serve(published ? photos.find(providerId, photoId).orElse(null) : null,
      CacheControl.maxAge(Duration.ofDays(1)).cachePublic());
 }

 private ResponseEntity<Resource> serve(ProviderPhoto photo, CacheControl cache) {
  if (photo == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  Resource file = storage.load(photo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  return ResponseEntity.ok()
      .contentType(MediaType.parseMediaType(photo.getContentType()))
      .contentLength(photo.getSizeBytes())
      .cacheControl(cache)
      .header("X-Content-Type-Options", "nosniff")
      .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
      .body(file);
 }

 private ProviderProfile ownProfile(Principal principal) {
  var owner = users.findByEmail(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  return profiles.findByOwnerUserId(owner.getId()).stream().findFirst()
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Előbb hozza létre a szolgáltatói profilját."));
 }
}
