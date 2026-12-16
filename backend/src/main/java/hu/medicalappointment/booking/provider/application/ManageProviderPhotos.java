package hu.medicalappointment.booking.provider.application;

import hu.medicalappointment.booking.provider.domain.ProviderPhoto;
import hu.medicalappointment.booking.provider.infrastructure.PhotoStorage;
import hu.medicalappointment.booking.provider.infrastructure.ProviderPhotoJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Rendelőfotók feltöltése, sorrendje és törlése; a típust a fájl tartalma dönti el. */
@Service
public class ManageProviderPhotos {
 public static final int MAX_BYTES = 5 * 1024 * 1024;
 public static final int MAX_PHOTOS = 10;
 private final ProviderPhotoJpaRepository photos;
 private final ProviderProfileJpaRepository profiles;
 private final PhotoStorage storage;

 public ManageProviderPhotos(ProviderPhotoJpaRepository photos, ProviderProfileJpaRepository profiles, PhotoStorage storage) {
  this.photos = photos;
  this.profiles = profiles;
  this.storage = storage;
 }

 @Transactional
 public ProviderPhoto upload(UUID profileId, byte[] content, String caption) {
  profiles.findForUpdate(profileId).orElseThrow();
  if (content == null || content.length == 0) throw new InvalidPhotoException("Válasszon ki egy képfájlt.");
  if (content.length > MAX_BYTES) throw new InvalidPhotoException("A kép legfeljebb 5 MB lehet.");
  String contentType = detectType(content)
      .orElseThrow(() -> new InvalidPhotoException("Csak JPEG, PNG vagy WebP kép tölthető fel."));
  String text = caption == null ? null : caption.strip();
  if (text != null && text.length() > 200) throw new InvalidPhotoException("A képaláírás legfeljebb 200 karakter lehet.");
  var existing = photos.findByProviderProfileIdOrderBySortOrderAscCreatedAtAsc(profileId);
  if (existing.size() >= MAX_PHOTOS) throw new InvalidPhotoException("Rendelőnként legfeljebb 10 kép tölthető fel.");
  int nextOrder = existing.isEmpty() ? 0 : existing.getLast().getSortOrder() + 1;
  var photo = photos.save(new ProviderPhoto(UUID.randomUUID(), profileId, contentType, content.length,
      text == null || text.isEmpty() ? null : text, nextOrder));
  storage.store(photo, content);
  // Ha a tranzakció mégis visszagörgetődik, a már kiírt fájl ne maradjon árván.
  TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
   @Override public void afterCompletion(int status) { if (status != STATUS_COMMITTED) storage.delete(photo); }
  });
  return photo;
 }

 @Transactional
 public void delete(UUID profileId, UUID photoId) {
  var photo = own(profileId, photoId);
  photos.delete(photo);
  TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
   @Override public void afterCommit() { storage.delete(photo); }
  });
 }

 /** Egy hellyel előrébb vagy hátrébb mozgatja a képet; a sorrend újraszámozódik. */
 @Transactional
 public void move(UUID profileId, UUID photoId, boolean up) {
  own(profileId, photoId);
  List<ProviderPhoto> ordered = new ArrayList<>(photos.findByProviderProfileIdOrderBySortOrderAscCreatedAtAsc(profileId));
  int index = -1;
  for (int i = 0; i < ordered.size(); i++) if (ordered.get(i).getId().equals(photoId)) index = i;
  int target = up ? index - 1 : index + 1;
  if (index < 0 || target < 0 || target >= ordered.size()) return;
  ordered.add(target, ordered.remove(index));
  for (int i = 0; i < ordered.size(); i++) ordered.get(i).moveTo(i);
 }

 public List<ProviderPhoto> list(UUID profileId) {
  return photos.findByProviderProfileIdOrderBySortOrderAscCreatedAtAsc(profileId);
 }

 public Optional<ProviderPhoto> find(UUID profileId, UUID photoId) {
  return photos.findById(photoId).filter(photo -> photo.getProviderProfileId().equals(profileId));
 }

 private ProviderPhoto own(UUID profileId, UUID photoId) {
  return find(profileId, photoId).orElseThrow(PhotoNotFoundException::new);
 }

 /** JPEG, PNG és WebP felismerése a fájl első bájtjai alapján. */
 static Optional<String> detectType(byte[] content) {
  if (startsWith(content, 0, 0xFF, 0xD8, 0xFF)) return Optional.of("image/jpeg");
  if (startsWith(content, 0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) return Optional.of("image/png");
  if (startsWith(content, 0, 'R', 'I', 'F', 'F') && startsWith(content, 8, 'W', 'E', 'B', 'P')) return Optional.of("image/webp");
  return Optional.empty();
 }

 private static boolean startsWith(byte[] content, int offset, int... expected) {
  if (content.length < offset + expected.length) return false;
  return Arrays.equals(Arrays.copyOfRange(content, offset, offset + expected.length),
      toBytes(expected));
 }

 private static byte[] toBytes(int[] values) {
  byte[] bytes = new byte[values.length];
  for (int i = 0; i < values.length; i++) bytes[i] = (byte) values[i];
  return bytes;
 }

 public static class InvalidPhotoException extends RuntimeException {
  public InvalidPhotoException(String message) { super(message); }
 }

 public static class PhotoNotFoundException extends RuntimeException {}
}
