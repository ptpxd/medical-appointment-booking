package hu.medicalappointment.booking.catalog.application;

import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.common.application.ProviderOfferChanged;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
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
 private final ApplicationEventPublisher events;

 public ManageServiceCatalog(ServiceOfferingJpaRepository services, ProviderProfileJpaRepository profiles,
     ServiceCategoryJpaRepository categories, AvailabilitySlotJpaRepository slots, ApplicationEventPublisher events) {
  this.services = services;
  this.profiles = profiles;
  this.categories = categories;
  this.slots = slots;
  this.events = events;
 }

 /** Új szolgáltatás; az ellátáskategória kötelező, és csak előre megadott (alap) kategória lehet. */
 @Transactional
 public ServiceOffering create(UUID ownerId, UUID profileId, String name, String description, Integer duration, UUID categoryId) {
  if (profileId == null) throw new IllegalArgumentException("Előbb hozza létre a szolgáltatói profilját.");
  var profile = profiles.findForUpdate(profileId).orElseThrow(() -> new EntityNotFoundException("Profile not found"));
  if (!Objects.equals(profile.getOwnerUserId(), ownerId)) throw new SecurityException("Profile owner mismatch");
  validate(name, description, duration);
  boolean predefinedCategory = categoryId != null
      && categories.findById(categoryId).map(ServiceCategory::isPredefined).orElse(false);
  if (!predefinedCategory) throw new IllegalArgumentException("Válasszon ellátáskategóriát a listából.");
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
  var offering = services.findById(serviceId).orElseThrow(() -> new IllegalArgumentException("A szolgáltatás nem található."));
  if (!Objects.equals(offering.getProviderProfileId(), profileId)) throw new SecurityException("Foreign service");
  validate(name, description, duration);
  // A régi, automatikusan létrehozott kategória megtartható; váltani csak alapkategóriára lehet.
  boolean allowedCategory = categoryId != null && (categoryId.equals(offering.getCategoryId())
      || categories.findById(categoryId).map(ServiceCategory::isPredefined).orElse(false));
  if (!allowedCategory) throw new IllegalArgumentException("Válasszon ellátáskategóriát a listából.");
  if (status == null) throw new IllegalArgumentException("Válassza ki a szolgáltatás állapotát.");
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
  events.publishEvent(new ProviderOfferChanged(profileId));
 }

 private static void validate(String name, String description, Integer duration) {
  if (name == null || name.isBlank() || name.length() > 160)
   throw new IllegalArgumentException("A megnevezés kötelező, legfeljebb 160 karakter.");
  if (description != null && description.length() > 4000)
   throw new IllegalArgumentException("A leírás legfeljebb 4000 karakter lehet.");
  if (duration == null || duration < 1 || duration > 480)
   throw new IllegalArgumentException("Az időtartam 1 és 480 perc között lehet.");
 }
}
