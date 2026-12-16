package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {BookingController.class, PatientBookingController.class})
@Import(SecurityConfiguration.class)
class BookingControllerIntegrationTest {
 @Autowired MockMvc mvc;
 @MockitoBean CreateBookingService service;
 @MockitoBean BookingJpaRepository bookings;
 @MockitoBean UserJpaRepository users;
 @MockitoBean CancelProviderBookingService cancellation;

 @Test
 void bookingResponsesAndRoleAndCsrfRulesAreEnforcedOverHttp() throws Exception {
  UUID patientId = UUID.randomUUID(), slotId = UUID.randomUUID(), key = UUID.randomUUID();
  var account = new User(patientId, "patient@example.test", "hash", User.Role.PATIENT);
  OffsetDateTime start = OffsetDateTime.now().plusDays(1);
  var booking = new Booking(UUID.randomUUID(), patientId, UUID.randomUUID(), UUID.randomUUID(),
      slotId, start, start.plusMinutes(30), key, "hash");
  when(users.findByEmail(account.getEmail())).thenReturn(Optional.of(account));
  when(service.createWithResult(patientId, slotId, key))
      .thenReturn(new CreateBookingService.BookingResult(booking, false))
      .thenReturn(new CreateBookingService.BookingResult(booking, true))
      .thenThrow(new CreateBookingService.ConflictException("Unavailable", List.of()));
  String body = "{\"availabilitySlotId\":\"" + slotId + "\"}";

  mvc.perform(post("/api/bookings").with(csrf()).header("Idempotency-Key", key)
      .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/bookings").with(user("provider").roles("PROVIDER")).with(csrf())
      .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isForbidden());
  mvc.perform(post("/api/bookings").with(user(account.getEmail()).roles("PATIENT"))
      .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isForbidden());
  mvc.perform(post("/api/bookings").with(user(account.getEmail()).roles("PATIENT")).with(csrf())
      .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(booking.getId().toString()))
      .andExpect(jsonPath("$.serviceId").value(booking.getServiceId().toString()))
      .andExpect(jsonPath("$.idempotencyKey").doesNotExist()).andExpect(jsonPath("$.payloadHash").doesNotExist());
  mvc.perform(post("/api/bookings").with(user(account.getEmail()).roles("PATIENT")).with(csrf())
      .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(booking.getId().toString()));
  mvc.perform(post("/api/bookings").with(user(account.getEmail()).roles("PATIENT")).with(csrf())
      .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isConflict()).andExpect(jsonPath("$.alternatives").isArray());
 }
}
