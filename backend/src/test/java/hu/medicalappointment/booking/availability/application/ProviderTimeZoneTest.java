package hu.medicalappointment.booking.availability.application;

import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.catalog.application.ManageServiceCatalog;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.application.ManageProviderProfileService;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.provider.web.ProviderPortalViewController;
import org.junit.jupiter.api.BeforeEach;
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

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProviderPortalViewController.class)
@Import(SecurityConfiguration.class)
class ProviderTimeZoneTest {
 @Autowired MockMvc mvc;
 @MockitoBean ProviderProfileJpaRepository profiles;
 @MockitoBean UserJpaRepository users;
 @MockitoBean ServiceOfferingJpaRepository services;
 @MockitoBean ServiceCategoryJpaRepository categories;
 @MockitoBean AvailabilitySlotJpaRepository slots;
 @MockitoBean BookingJpaRepository bookings;
 @MockitoBean ManageProviderProfileService profileManager;
 @MockitoBean ManageServiceCatalog serviceManager;
 @MockitoBean ManageAvailabilityService availabilityManager;
 @MockitoBean CancelProviderBookingService bookingManager;
 @MockitoBean hu.medicalappointment.booking.location.application.SettlementDirectory settlements;

 UUID owner = UUID.randomUUID();
 ProviderProfile profile = new ProviderProfile(UUID.randomUUID(), owner);

 @BeforeEach
 void setUp() {
  when(users.findByEmail("provider")).thenReturn(Optional.of(new User(owner, "provider", "hash", User.Role.PROVIDER)));
  when(profiles.findByOwnerUserId(owner)).thenReturn(List.of(profile));
 }

 @Test
 void rejectsNonexistentAndAmbiguousStartAndEndTimes() throws Exception {
  for (String value : List.of("2026-03-29T02:30", "2026-10-25T02:30")) {
   for (String path : List.of("/provider/availability", "/provider/availability/" + UUID.randomUUID() + "/edit")) {
    for (boolean invalidStart : List.of(true, false)) {
     mvc.perform(post(path).with(user("provider").roles("PROVIDER")).with(csrf())
         .param("serviceId", UUID.randomUUID().toString())
         .param("startsAt", invalidStart ? value : value.substring(0, 11) + "01:30")
         .param("endsAt", invalidStart ? value.substring(0, 11) + "04:00" : value))
         .andExpect(status().is3xxRedirection())
         .andExpect(flash().attribute("errorMessage", containsString("idő")));
    }
   }
  }
  verifyNoInteractions(availabilityManager);
 }

 @Test
 void convertsUnambiguousWinterAndSummerTimesUsingProviderZone() throws Exception {
  UUID service = UUID.randomUUID();
  for (String date : List.of("2027-01-15", "2027-07-15")) {
   mvc.perform(post("/provider/availability").with(user("provider").roles("PROVIDER")).with(csrf())
       .param("serviceId", service.toString()).param("startsAt", date + "T10:00").param("endsAt", date + "T10:30"))
       .andExpect(status().is3xxRedirection())
       .andExpect(flash().attribute("successMessage", containsString("sikerült")));
  }
  verify(availabilityManager).create(owner, profile.getId(), service,
      OffsetDateTime.parse("2027-01-15T10:00:00+01:00"), OffsetDateTime.parse("2027-01-15T10:30:00+01:00"));
  verify(availabilityManager).create(owner, profile.getId(), service,
      OffsetDateTime.parse("2027-07-15T10:00:00+02:00"), OffsetDateTime.parse("2027-07-15T10:30:00+02:00"));
 }
}
