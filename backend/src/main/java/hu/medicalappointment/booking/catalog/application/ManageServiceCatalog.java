package hu.medicalappointment.booking.catalog.application;

import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.List;
import java.util.UUID;
import java.time.OffsetDateTime;

@Service
public class ManageServiceCatalog {
 private final ServiceOfferingJpaRepository services;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceCategoryJpaRepository categories;
 private final AvailabilitySlotJpaRepository slots;

 public ManageServiceCatalog(ServiceOfferingJpaRepository services, ProviderProfileJpaRepository profiles,
     ServiceCategoryJpaRepository categories, AvailabilitySlotJpaRepository slots) {
  this.services = services;
  this.profiles = profiles;
  this.categories = categories;
  this.slots = slots;
 }

 @Transactional
 public ServiceOffering create(UUID ownerId, UUID profileId, String name, String description, Integer duration) {
  return create(ownerId, profileId, name, description, duration, null);
 }

 @Transactional
 public ServiceOffering create(UUID ownerId, UUID profileId, String name, String description, Integer duration, UUID categoryId) {
  if (profileId == null) throw new IllegalArgumentException("profileId is required");
  var profile = profiles.findForUpdate(profileId).orElseThrow(() -> new EntityNotFoundException("Profile not found"));
  if (!Objects.equals(profile.getOwnerUserId(), ownerId)) throw new SecurityException("Profile owner mismatch");
  if (name == null || name.isBlank() || name.length() > 160) throw new IllegalArgumentException("Invalid name");
  if (description != null && description.length() > 4000) throw new IllegalArgumentException("Invalid description");
  if (duration == null || duration < 1 || duration > 480) throw new IllegalArgumentException("Invalid durationMinutes");
  if (categoryId == null) {
   categoryId = UUID.randomUUID();
   categories.save(new ServiceCategory(categoryId, name.strip()));
  } else if (!categories.existsById(categoryId)) {
   throw new IllegalArgumentException("Unknown service category");
  }
  var offering = new ServiceOffering(UUID.randomUUID(), profileId, name, duration);
  offering.setDescription(description);
  offering.setCategoryId(categoryId);
  return services.save(offering);
 }

 @Transactional
 public void update(UUID ownerId, UUID profileId, UUID serviceId, String name, String description,
     Integer duration, UUID categoryId, ServiceOffering.Status status) {
  var profile = profiles.findForUpdate(profileId).orElseThrow();
  if (!Objects.equals(profile.getOwnerUserId(), ownerId)) throw new SecurityException("Profile owner mismatch");
  var offering = services.findById(serviceId).orElseThrow(() -> new IllegalArgumentException("Service not found"));
  if (!Objects.equals(offering.getProviderProfileId(), profileId)) throw new SecurityException("Foreign service");
  if (name == null || name.isBlank() || name.length() > 160) throw new IllegalArgumentException("Invalid name");
  if (description != null && description.length() > 4000) throw new IllegalArgumentException("Invalid description");
  if (duration == null || duration < 1 || duration > 480) throw new IllegalArgumentException("Invalid durationMinutes");
  if (categoryId == null || !categories.existsById(categoryId)) throw new IllegalArgumentException("Unknown service category");
  if (status == null) throw new IllegalArgumentException("Invalid service status");
  if (!duration.equals(offering.getDurationMinutes())
      && slots.existsByServiceIdAndStatusInAndStartsAtAfter(serviceId,
          List.of(AvailabilitySlot.Status.OPEN, AvailabilitySlot.Status.BOOKED), OffsetDateTime.now())) {
   throw new IllegalStateException("Jövőbeli nyitott vagy foglalt időpont mellett az időtartam nem módosítható.");
  }
  offering.setName(name);
  offering.setDescription(description);
  offering.setDurationMinutes(duration);
  offering.setCategoryId(categoryId);
  offering.setStatus(status);
 }
}
