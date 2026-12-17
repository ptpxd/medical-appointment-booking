package hu.medicalappointment.booking.booking.web;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GuestBookingViewController.class)
@Import(SecurityConfiguration.class)
class GuestBookingViewControllerTest {
 @Autowired MockMvc mvc;
 @MockitoBean GuestBookingService guestBookings;
 @MockitoBean CancelProviderBookingService cancellation;
 @MockitoBean ProviderProfileJpaRepository profiles;
 @MockitoBean ServiceOfferingJpaRepository services;
 @MockitoBean AvailabilitySlotJpaRepository slots;
 @MockitoBean hu.medicalappointment.booking.booking.application.RescheduleBookingService rescheduling;

 @Test
 void anonymousVisitorCanRequestBookingWithoutLogin() throws Exception {
  UUID slot = UUID.randomUUID(), key = UUID.randomUUID();
  mvc.perform(post("/bookings").with(csrf()).param("availabilitySlotId", slot.toString())
          .param("idempotencyKey", key.toString()).param("guestName", "Teszt Elek")
          .param("guestEmail", "elek@example.test").param("privacyAccepted", "true"))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/bookings/requested"));
  verify(guestBookings).request(slot, key, "Teszt Elek", "elek@example.test", true);
 }

 @Test
 void requestWithoutCsrfIsRejected() throws Exception {
  mvc.perform(post("/bookings").param("idempotencyKey", UUID.randomUUID().toString()))
      .andExpect(status().isForbidden());
  verify(guestBookings, never()).request(any(), any(), any(), any(), anyBoolean());
 }

 @Test
 void conflictReturnsToProviderPageKeepingEnteredData() throws Exception {
  UUID provider = UUID.randomUUID(), service = UUID.randomUUID(), slotId = UUID.randomUUID();
  var start = OffsetDateTime.now().plusDays(1);
  when(slots.findById(slotId)).thenReturn(Optional.of(new AvailabilitySlot(slotId, provider, service, start, start.plusMinutes(30))));
  when(guestBookings.request(any(), any(), anyString(), anyString(), anyBoolean()))
      .thenThrow(new CreateBookingService.ConflictException("taken", List.of()));
  mvc.perform(post("/bookings").with(csrf()).param("availabilitySlotId", slotId.toString())
          .param("idempotencyKey", UUID.randomUUID().toString()).param("guestName", "Teszt Elek")
          .param("guestEmail", "elek@example.test").param("privacyAccepted", "true"))
      .andExpect(status().is3xxRedirection())
      .andExpect(redirectedUrl("/providers/" + provider + "?serviceId=" + service))
      .andExpect(flash().attribute("guestEmail", "elek@example.test"))
      .andExpect(flash().attributeExists("errorMessage"));
 }

 @Test
 void invalidLinksRevealNothing() throws Exception {
  UUID id = UUID.randomUUID();
  when(guestBookings.findForManagement(eq(id), anyString())).thenThrow(new GuestBookingService.InvalidLinkException());
  when(guestBookings.findForConfirmation(eq(id), anyString())).thenThrow(new GuestBookingService.InvalidLinkException());
  mvc.perform(get("/bookings/manage").param("id", id.toString()).param("token", "forged")).andExpect(status().isNotFound());
  mvc.perform(get("/bookings/confirm").param("id", id.toString()).param("token", "forged")).andExpect(status().isNotFound());
  mvc.perform(post("/bookings/manage/cancel").with(csrf()).param("id", id.toString()).param("token", "forged"))
      .andExpect(status().isNotFound());
  verify(cancellation, never()).cancelForGuest(any());
 }

 @Test
 void manageLinkRequestAlwaysGivesTheSameAnswer() throws Exception {
  mvc.perform(post("/bookings/manage-request").with(csrf()).param("email", "unknown@example.test"))
      .andExpect(status().is3xxRedirection())
      .andExpect(flash().attribute("successMessage",
          org.hamcrest.Matchers.startsWith("Ha ehhez az e-mail címhez tartozik jövőbeli foglalás")));
 }
}
