package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PatientBookingViewController.class)
@Import(SecurityConfiguration.class)
class PatientBookingViewControllerTest {
 @Autowired private MockMvc mvc;
 @MockitoBean private CreateBookingService createBooking;
 @MockitoBean private CancelProviderBookingService cancellation;
 @MockitoBean private BookingJpaRepository bookings;
 @MockitoBean private UserJpaRepository users;
 @MockitoBean private ProviderProfileJpaRepository profiles;
 @MockitoBean private ServiceOfferingJpaRepository services;
 @MockitoBean private AvailabilitySlotJpaRepository slots;

 private final UUID patientId = UUID.randomUUID();

 @BeforeEach
 void setUp() {
  when(users.findByEmail("patient")).thenReturn(Optional.of(
      new User(patientId, "patient", "hash", User.Role.PATIENT)));
 }

 @Test
 void bookingConflictRedirectsWithoutSuccessMessage() throws Exception {
  UUID slotId = UUID.randomUUID();
  UUID providerId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  UUID key = UUID.randomUUID();
  AvailabilitySlot slot = new AvailabilitySlot(slotId, providerId, serviceId,
      OffsetDateTime.now().plusDays(1), OffsetDateTime.now().plusDays(1).plusMinutes(30));
  when(slots.findById(slotId)).thenReturn(Optional.of(slot));
  doThrow(new CreateBookingService.ConflictException("Unavailable", java.util.List.of()))
      .when(createBooking).create(patientId, slotId, key);

  mvc.perform(post("/bookings").with(user("patient").roles("PATIENT")).with(csrf())
          .param("availabilitySlotId", slotId.toString()).param("idempotencyKey", key.toString()))
      .andExpect(status().is3xxRedirection())
      .andExpect(redirectedUrl("/providers/" + providerId + "?serviceId=" + serviceId))
      .andExpect(flash().attribute("errorMessage", containsString("már nem lehet lefoglalni")))
      .andExpect(flash().attributeCount(1));
 }

 @Test
 void cancellationRequiresCsrfAndReportsConflictWithoutSuccess() throws Exception {
  UUID bookingId = UUID.randomUUID();
  doThrow(new CreateBookingService.ConflictException("Unavailable", java.util.List.of()))
      .when(cancellation).cancelForPatient(patientId, bookingId);
  mvc.perform(post("/bookings/{id}/cancel", bookingId).with(user("patient").roles("PATIENT")))
      .andExpect(status().isForbidden());
  mvc.perform(post("/bookings/{id}/cancel", bookingId).with(user("patient").roles("PATIENT")).with(csrf()))
      .andExpect(status().is3xxRedirection())
      .andExpect(redirectedUrl("/bookings/mine"))
      .andExpect(flash().attribute("errorMessage", containsString("nem mondható le")))
      .andExpect(flash().attributeCount(1));
 }

 @Test
 void successfulBookingRedirectsToServerCreatedConfirmation() throws Exception {
  UUID slotId = UUID.randomUUID();
  UUID key = UUID.randomUUID();
  UUID bookingId = UUID.randomUUID();
  Booking booking = new Booking(bookingId, patientId, UUID.randomUUID(), UUID.randomUUID(), slotId,
      OffsetDateTime.now().plusDays(1), OffsetDateTime.now().plusDays(1).plusMinutes(30), key, "hash");
  when(createBooking.create(patientId, slotId, key)).thenReturn(booking);

  mvc.perform(post("/bookings").with(user("patient").roles("PATIENT")).with(csrf())
          .param("availabilitySlotId", slotId.toString()).param("idempotencyKey", key.toString()))
      .andExpect(status().is3xxRedirection())
      .andExpect(redirectedUrl("/bookings/" + bookingId));
 }
 @Test
 void patientCannotViewAnotherPatientsConfirmation() throws Exception {
  UUID bookingId = UUID.randomUUID();
  Booking booking = new Booking(bookingId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
      UUID.randomUUID(), OffsetDateTime.now().plusDays(1), OffsetDateTime.now().plusDays(1).plusMinutes(30),
      UUID.randomUUID(), "hash");
  when(bookings.findById(bookingId)).thenReturn(Optional.of(booking));

  mvc.perform(get("/bookings/{bookingId}", bookingId).with(user("patient").roles("PATIENT")))
      .andExpect(status().isForbidden());
 }

 @Test
 void bookingStorageFailureRedirectsForStatusCheckWithoutSuccess() throws Exception {
  UUID slotId = UUID.randomUUID();
  UUID key = UUID.randomUUID();
  doThrow(new DataAccessResourceFailureException("database unavailable"))
      .when(createBooking).create(patientId, slotId, key);

  mvc.perform(post("/bookings").with(user("patient").roles("PATIENT")).with(csrf())
          .param("availabilitySlotId", slotId.toString()).param("idempotencyKey", key.toString()))
      .andExpect(status().is3xxRedirection())
      .andExpect(redirectedUrl("/bookings/mine"))
      .andExpect(flash().attribute("errorMessage", containsString("állapotát most nem tudjuk megerősíteni")))
      .andExpect(flash().attributeCount(1));
 }

 @Test
 void bookingListStorageFailureShowsUnavailableState() throws Exception {
  when(bookings.findByPatientUserId(patientId))
      .thenThrow(new DataAccessResourceFailureException("database unavailable"));

  mvc.perform(get("/bookings/mine").with(user("patient").roles("PATIENT")))
      .andExpect(status().isServiceUnavailable())
      .andExpect(content().string(containsString("A foglalási adatok most nem érhetők el")));
 }}