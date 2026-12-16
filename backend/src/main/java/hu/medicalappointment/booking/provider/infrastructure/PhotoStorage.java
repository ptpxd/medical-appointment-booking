package hu.medicalappointment.booking.provider.infrastructure;

import hu.medicalappointment.booking.provider.domain.ProviderPhoto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Képfájlok a feltöltési mappában: {@code <mappa>/<profilazonosító>/<fotóazonosító>.<kiterjesztés>}.
 * Az útvonal csak azonosítókból áll; a feltöltött fájl nevét nem használjuk.
 */
@Component
public class PhotoStorage {
 private static final Logger log = LoggerFactory.getLogger(PhotoStorage.class);
 private final Path root;

 public PhotoStorage(@Value("${booking.uploads.dir:./data/uploads}") String root) {
  this.root = Path.of(root).toAbsolutePath().normalize();
 }

 /** Ideiglenes fájlba ír, majd atomian a helyére teszi, így félkész kép nem látszik. */
 public void store(ProviderPhoto photo, byte[] content) {
  Path target = pathOf(photo);
  try {
   Files.createDirectories(target.getParent());
   Path temp = Files.createTempFile(target.getParent(), "upload-", ".tmp");
   try {
    Files.write(temp, content);
    Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
   } finally {
    Files.deleteIfExists(temp);
   }
  } catch (IOException exception) {
   throw new UncheckedIOException("Cannot store photo", exception);
  }
 }

 public Optional<Resource> load(ProviderPhoto photo) {
  Path path = pathOf(photo);
  return Files.isReadable(path) ? Optional.of(new FileSystemResource(path)) : Optional.empty();
 }

 /** A rekord törlése után hívandó; a sikertelen fájltörlés csak naplózott (árva fájl, nem adatvesztés). */
 public void delete(ProviderPhoto photo) {
  try {
   Files.deleteIfExists(pathOf(photo));
  } catch (IOException exception) {
   log.warn("Photo file {} could not be deleted ({})", photo.getId(), exception.getClass().getSimpleName());
  }
 }

 private Path pathOf(ProviderPhoto photo) {
  Path path = root.resolve(photo.getProviderProfileId().toString())
      .resolve(photo.getId() + "." + photo.getExtension()).normalize();
  if (!path.startsWith(root)) throw new IllegalStateException("Invalid photo path");
  return path;
 }
}
