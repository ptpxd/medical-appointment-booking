package hu.medicalappointment.booking.booking.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

/**
 * Egy foglalás megszűnésekor (lemondás, lejárat) a slot újra nyitott lesz, ha még foglalható
 * (jövőbeli, közzétett szolgáltató, aktív szolgáltatás); különben lezárt.
 */
@Component
class BookingSlotRelease {
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;

 BookingSlotRelease(ProviderProfileJpaRepository profiles, ServiceOfferingJpaRepository services) {
  this.profiles = profiles;
  this.services = services;
 }

 /** A slotnak zárolva kell lennie a hívó tranzakciójában. */
 void release(AvailabilitySlot slot, OffsetDateTime now) {
  if (slot.getStatus() != AvailabilitySlot.Status.BOOKED) return;
  slot.setStatus(isBookable(slot, now) ? AvailabilitySlot.Status.OPEN : AvailabilitySlot.Status.CLOSED);
 }

 boolean isBookable(AvailabilitySlot slot, OffsetDateTime now) {
  var profile = profiles.findById(slot.getProviderProfileId()).orElse(null);
  var offering = services.findById(slot.getServiceId()).orElse(null);
  return profile != null && offering != null
      && slot.getStartsAt().isAfter(now)
      && profile.getStatus() == ProviderProfile.Status.PUBLISHED
      && offering.getStatus() == ServiceOffering.Status.ACTIVE
      && offering.getProviderProfileId().equals(profile.getId());
 }
}
