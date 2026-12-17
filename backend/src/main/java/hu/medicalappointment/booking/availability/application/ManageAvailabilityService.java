package hu.medicalappointment.booking.availability.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.common.application.ProviderOfferChanged;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class ManageAvailabilityService {
 private final AvailabilitySlotJpaRepository slots;
 private final ServiceOfferingJpaRepository services;
 private final ProviderProfileJpaRepository profiles;
 private final ApplicationEventPublisher events;

 public ManageAvailabilityService(AvailabilitySlotJpaRepository slots, ServiceOfferingJpaRepository services,
     ProviderProfileJpaRepository profiles, ApplicationEventPublisher events) {
  this.slots = slots; this.services = services; this.profiles = profiles; this.events = events;
 }

 @Transactional
 public AvailabilitySlot create(UUID ownerId, UUID profileId, UUID serviceId, OffsetDateTime from, OffsetDateTime to) {
  if (profileId == null || serviceId == null) throw new IllegalArgumentException("profileId and serviceId are required");
  var profile = profiles.findForUpdate(profileId).orElseThrow(() -> new EntityNotFoundException("Profile not found"));
  if (!Objects.equals(profile.getOwnerUserId(), ownerId)) throw new SecurityException("Profile owner mismatch");
  var service = services.findById(serviceId).orElseThrow(() -> new EntityNotFoundException("Service not found"));
  if (!Objects.equals(service.getProviderProfileId(), profileId) || service.getStatus() != ServiceOffering.Status.ACTIVE) {
   throw new IllegalArgumentException("Inactive or foreign service");
  }
  validateTime(service, from, to);
  if (slots.overlaps(profileId, List.of(AvailabilitySlot.Status.OPEN, AvailabilitySlot.Status.BOOKED), from, to)) {
   throw new ConflictException("Az időpont átfed egy meglévő időponttal.");
  }
  var slot = slots.save(new AvailabilitySlot(UUID.randomUUID(), profileId, serviceId, from, to));
  events.publishEvent(new ProviderOfferChanged(profileId));
  return slot;
 }

 @Transactional
 public void reschedule(UUID ownerId, UUID profileId, UUID slotId, OffsetDateTime from, OffsetDateTime to) {
  var slot = slots.findForUpdate(slotId).orElseThrow(() -> new IllegalArgumentException("Időpont nem található."));
  var profile = profiles.findForUpdate(profileId).orElseThrow();
  if (!Objects.equals(profile.getOwnerUserId(), ownerId)) throw new SecurityException("Profile owner mismatch");
  if (!Objects.equals(slot.getProviderProfileId(), profileId)) throw new SecurityException("Foreign slot");
  if (slot.getStatus() != AvailabilitySlot.Status.OPEN) throw new ConflictException("Csak nyitott időpont módosítható.");
  var service = services.findById(slot.getServiceId()).orElseThrow();
  if (service.getStatus() != ServiceOffering.Status.ACTIVE || !Objects.equals(service.getProviderProfileId(), profileId)) {
   throw new IllegalArgumentException("Inactive or foreign service");
  }
  validateTime(service, from, to);
  if (slots.overlapsOther(profileId, slotId, List.of(AvailabilitySlot.Status.OPEN, AvailabilitySlot.Status.BOOKED), from, to)) {
   throw new ConflictException("Az időpont átfed egy meglévő időponttal.");
  }
  slot.reschedule(from, to);
  events.publishEvent(new ProviderOfferChanged(profileId));
 }

 private void validateTime(ServiceOffering service, OffsetDateTime from, OffsetDateTime to) {
  if (from == null || to == null || !from.isAfter(OffsetDateTime.now())
      || !Duration.between(from.toInstant(), to.toInstant()).equals(Duration.ofMinutes(service.getDurationMinutes()))) {
   throw new IllegalArgumentException("Az időpontnak jövőbelinek kell lennie, és meg kell egyeznie a szolgáltatás időtartamával.");
  }
 }

 @Transactional
 public void close(UUID ownerId, UUID profileId, UUID slotId) {
  var profile = profiles.findById(profileId).orElseThrow(() -> new EntityNotFoundException("Profile not found"));
  if (!Objects.equals(profile.getOwnerUserId(), ownerId)) throw new SecurityException("Profile owner mismatch");
  var slot = slots.findForUpdate(slotId).orElseThrow(() -> new EntityNotFoundException("Slot not found"));
  if (!Objects.equals(slot.getProviderProfileId(), profileId)) throw new SecurityException("Foreign slot");
  if (slot.getStatus() == AvailabilitySlot.Status.BOOKED) throw new ConflictException("Foglalt időpont közvetlenül nem zárható le; előbb mondja le a foglalást.");
  slot.setStatus(AvailabilitySlot.Status.CLOSED);
  events.publishEvent(new ProviderOfferChanged(profileId));
 }

 public static class ConflictException extends RuntimeException {
  public ConflictException(String message) { super(message); }
 }
}
