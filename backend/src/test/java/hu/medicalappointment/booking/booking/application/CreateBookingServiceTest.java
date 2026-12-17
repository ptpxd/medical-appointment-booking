package hu.medicalappointment.booking.booking.application;

import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventRepository;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import io.micrometer.core.instrument.Counter;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateBookingServiceTest {
 @Mock AvailabilitySlotJpaRepository slots;
 @Mock BookingJpaRepository bookings;
 @Mock OutboxEventRepository outbox;
 @Mock UserJpaRepository users;
 @Mock ProviderProfileJpaRepository profiles;
 @Mock ServiceOfferingJpaRepository services;
 @Mock Counter conflicts;
 @Mock SlotAlternatives alternatives;
 @InjectMocks CreateBookingService service;

 @Test
 void matchingReplayReturnsTheOriginalBooking() {
  UUID patient = UUID.randomUUID();
  UUID slot = UUID.randomUUID();
  UUID key = UUID.randomUUID();
  Booking original = booking(patient, slot, key);
  when(bookings.findByPatientUserIdAndIdempotencyKey(patient, key)).thenReturn(Optional.of(original));

  assertSame(original, service.create(patient, slot, key));
  verifyNoInteractions(slots, outbox);
 }

 @Test
 void reusedKeyWithDifferentSlotIsRejected() {
  UUID patient = UUID.randomUUID();
  UUID key = UUID.randomUUID();
  Booking original = booking(patient, UUID.randomUUID(), key);
  when(bookings.findByPatientUserIdAndIdempotencyKey(patient, key)).thenReturn(Optional.of(original));

  assertThrows(CreateBookingService.ConflictException.class, () -> service.create(patient, UUID.randomUUID(), key));
  verifyNoInteractions(slots, outbox);
 }

 @Test
 void unpublishedProviderCannotBeBookedOrOfferedAsAnAlternative() {
  UUID patient = UUID.randomUUID();
  UUID slotId = UUID.randomUUID();
  UUID profileId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  var slot = new AvailabilitySlot(slotId, profileId, serviceId,
      OffsetDateTime.now().plusDays(1), OffsetDateTime.now().plusDays(1).plusMinutes(30));
  when(users.findForUpdate(patient)).thenReturn(Optional.of(new User(patient, "patient@example.test", "hash", User.Role.PATIENT)));
  when(slots.findForUpdate(slotId)).thenReturn(Optional.of(slot));
  when(profiles.findForUpdate(profileId)).thenReturn(Optional.of(new ProviderProfile(profileId, UUID.randomUUID())));
  when(services.findById(serviceId)).thenReturn(Optional.of(new ServiceOffering(serviceId, profileId, "Test", 30)));

  var conflict = assertThrows(CreateBookingService.ConflictException.class,
      () -> service.create(patient, slotId, UUID.randomUUID()));
  assertTrue(conflict.getAlternatives().isEmpty());
  verifyNoInteractions(outbox);
 }

 @Test
 void inactiveServiceCannotBeBooked() {
  UUID patient = UUID.randomUUID();
  UUID slotId = UUID.randomUUID();
  UUID profileId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  var slot = new AvailabilitySlot(slotId, profileId, serviceId,
      OffsetDateTime.now().plusDays(1), OffsetDateTime.now().plusDays(1).plusMinutes(30));
  var profile = new ProviderProfile(profileId, UUID.randomUUID());
  profile.publish();
  var offering = mock(ServiceOffering.class);
  when(offering.getStatus()).thenReturn(ServiceOffering.Status.INACTIVE);
  when(users.findForUpdate(patient)).thenReturn(Optional.of(new User(patient, "patient@example.test", "hash", User.Role.PATIENT)));
  when(slots.findForUpdate(slotId)).thenReturn(Optional.of(slot));
  when(profiles.findForUpdate(profileId)).thenReturn(Optional.of(profile));
  when(services.findById(serviceId)).thenReturn(Optional.of(offering));
  assertThrows(CreateBookingService.ConflictException.class,
      () -> service.create(patient, slotId, UUID.randomUUID()));
  verifyNoInteractions(outbox);
 }

 @Test
 void pastSlotCannotBeBooked() {
  UUID patient = UUID.randomUUID();
  UUID slotId = UUID.randomUUID();
  UUID profileId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  var slot = new AvailabilitySlot(slotId, profileId, serviceId,
      OffsetDateTime.now().minusDays(1), OffsetDateTime.now().minusDays(1).plusMinutes(30));
  var profile = new ProviderProfile(profileId, UUID.randomUUID());
  profile.publish();
  when(users.findForUpdate(patient)).thenReturn(Optional.of(new User(patient, "patient@example.test", "hash", User.Role.PATIENT)));
  when(slots.findForUpdate(slotId)).thenReturn(Optional.of(slot));
  when(profiles.findForUpdate(profileId)).thenReturn(Optional.of(profile));
  when(services.findById(serviceId)).thenReturn(Optional.of(new ServiceOffering(serviceId, profileId, "Test", 30)));
  assertThrows(CreateBookingService.ConflictException.class,
      () -> service.create(patient, slotId, UUID.randomUUID()));
  verifyNoInteractions(outbox);
 }

 private Booking booking(UUID patient, UUID slot, UUID key) {
  return new Booking(UUID.randomUUID(), patient, UUID.randomUUID(), UUID.randomUUID(), slot,
      OffsetDateTime.now().plusDays(1), OffsetDateTime.now().plusDays(1).plusMinutes(30),
      key, CreateBookingService.hash(slot.toString()));
 }
}
