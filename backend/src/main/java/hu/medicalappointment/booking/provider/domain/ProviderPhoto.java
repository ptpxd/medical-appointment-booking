package hu.medicalappointment.booking.provider.domain;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A rendelőről feltöltött kép metaadata; maga a fájl a feltöltési mappában van. */
@Entity
@Table(name = "provider_photo")
public class ProviderPhoto {
 @Id private UUID id;
 @Column(name = "provider_profile_id", nullable = false) private UUID providerProfileId;
 @Column(name = "content_type", nullable = false) private String contentType;
 @Column(name = "size_bytes", nullable = false) private int sizeBytes;
 private String caption;
 @Column(name = "sort_order", nullable = false) private int sortOrder;
 @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;

 protected ProviderPhoto() {}

 public ProviderPhoto(UUID id, UUID providerProfileId, String contentType, int sizeBytes, String caption, int sortOrder) {
  this.id = id;
  this.providerProfileId = providerProfileId;
  this.contentType = contentType;
  this.sizeBytes = sizeBytes;
  this.caption = caption;
  this.sortOrder = sortOrder;
  this.createdAt = OffsetDateTime.now();
 }

 public void moveTo(int sortOrder) { this.sortOrder = sortOrder; }

 public UUID getId() { return id; }
 public UUID getProviderProfileId() { return providerProfileId; }
 public String getContentType() { return contentType; }
 public int getSizeBytes() { return sizeBytes; }
 public String getCaption() { return caption; }
 public int getSortOrder() { return sortOrder; }
 public OffsetDateTime getCreatedAt() { return createdAt; }

 public String getExtension() {
  return switch (contentType) {
   case "image/png" -> "png";
   case "image/webp" -> "webp";
   default -> "jpg";
  };
 }
}
