package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
import hu.medicalappointment.booking.availability.application.ManageAvailabilityService;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.catalog.application.ManageServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.application.ManageProviderProfileService;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(ProviderPortalViewController.class)
@Import(SecurityConfiguration.class)
class ProviderPortalViewControllerTest {
 @Autowired private MockMvc mvc;
 @MockitoBean private ProviderProfileJpaRepository profiles;
 @MockitoBean private UserJpaRepository users;
 @MockitoBean private ServiceOfferingJpaRepository services;
 @MockitoBean private ServiceCategoryJpaRepository categories;
 @MockitoBean private AvailabilitySlotJpaRepository slots;
 @MockitoBean private BookingJpaRepository bookings;
 @MockitoBean private ManageProviderProfileService profileManager;
 @MockitoBean private ManageServiceCatalog serviceManager;
 @MockitoBean private ManageAvailabilityService availabilityManager;
 @MockitoBean private CancelProviderBookingService bookingManager;
 @MockitoBean private SettlementDirectory settlements;

 private final UUID ownerId = UUID.randomUUID();
 private final ProviderProfile profile = new ProviderProfile(UUID.randomUUID(), ownerId);

 @BeforeEach
 void setUp() {
  when(users.findByEmail("provider")).thenReturn(Optional.of(
      new User(ownerId, "provider", "hash", User.Role.PROVIDER)));
  when(profiles.findByOwnerUserId(ownerId)).thenReturn(List.of(profile));
 }

 @Test
 void providerCanRenderProfileServicesAvailabilityAndBookings() throws Exception {
  when(services.findByProviderProfileId(profile.getId())).thenReturn(List.of());
  when(bookings.findAll()).thenReturn(List.of());

  mvc.perform(get("/provider/profile").with(user("provider").roles("PROVIDER")))
      .andExpect(status().isOk())
      .andExpect(view().name("provider/profile-edit"))
      .andExpect(content().string(containsString("Profil mentése")));
  mvc.perform(get("/provider/services").with(user("provider").roles("PROVIDER")))
      .andExpect(status().isOk())
      .andExpect(view().name("provider/services"));
  mvc.perform(get("/provider/availability").with(user("provider").roles("PROVIDER")))
      .andExpect(status().isOk())
      .andExpect(view().name("provider/availability"));
  mvc.perform(get("/provider/bookings").with(user("provider").roles("PROVIDER")))
      .andExpect(status().isOk())
      .andExpect(view().name("provider/bookings"));
 }

 @Test
 void rendersExistingServiceAndSlotEditForms() throws Exception {
  UUID categoryId = UUID.randomUUID(), serviceId = UUID.randomUUID(), slotId = UUID.randomUUID();
  var service = new ServiceOffering(serviceId, profile.getId(), "Vizsgálat", 30);
  service.setCategoryId(categoryId);
  var start = OffsetDateTime.now().plusDays(2);
  var slot = new AvailabilitySlot(slotId, profile.getId(), serviceId, start, start.plusMinutes(30));
  when(services.findByProviderProfileId(profile.getId())).thenReturn(List.of(service));
  when(categories.findAllByOrderByNameAscIdAsc()).thenReturn(List.of(new ServiceCategory(categoryId, "Kategória")));
  when(slots.findByProviderProfileIdAndServiceIdAndStatus(profile.getId(), serviceId, AvailabilitySlot.Status.OPEN))
      .thenReturn(List.of(slot));
  mvc.perform(get("/provider/services").with(user("provider").roles("PROVIDER")))
      .andExpect(status().isOk()).andExpect(content().string(containsString("/provider/services/" + serviceId)))
      .andExpect(content().string(containsString("Kategória")));
  mvc.perform(get("/provider/availability").with(user("provider").roles("PROVIDER")))
      .andExpect(status().isOk()).andExpect(content().string(containsString("/provider/availability/" + slotId + "/edit")));
 }

 @Test
 void providerCanSaveProfileWithSettlementInsteadOfCoordinates() throws Exception {
  when(settlements.resolve("4024 Debrecen"))
      .thenReturn(new Settlement(7, "4024", "Debrecen", "Hajdú-Bihar", 47.5333, 21.6333));
  mvc.perform(post("/provider/profile").with(user("provider").roles("PROVIDER")).with(csrf())
          .param("displayName", "Rendelő B")
          .param("description", "Bemutatkozás")
          .param("publicContact", "info@example.test")
          .param("settlement", "4024 Debrecen")
          .param("streetAddress", "Kossuth utca 49. 4. emelet 14. ajtó"))
      .andExpect(status().is3xxRedirection())
      .andExpect(redirectedUrl("/provider/profile"))
      .andExpect(flash().attribute("successMessage", "A profil mentése sikerült."));
  verify(profileManager).save(any(User.class), argThat(saved ->
      saved.getDisplayName().equals("Rendelő B")
          && saved.getLatitude().equals(47.5333) && saved.getLongitude().equals(21.6333)
          && saved.getAddress().equals("4024 Debrecen, Kossuth utca 49. 4. emelet 14. ajtó")
          && saved.getSettlementId().equals(7)
          && saved.getTimeZone().equals("Europe/Budapest")));
 }

 @Test
 void unknownSettlementKeepsFormWithHungarianMessage() throws Exception {
  when(settlements.resolve("Nincsilyen")).thenThrow(new IllegalArgumentException("Ilyen település nem található: Nincsilyen"));
  mvc.perform(post("/provider/profile").with(user("provider").roles("PROVIDER")).with(csrf())
          .param("displayName", "Rendelő B")
          .param("settlement", "Nincsilyen")
          .param("streetAddress", "Fő utca 1."))
      .andExpect(status().isOk())
      .andExpect(view().name("provider/profile-edit"))
      .andExpect(content().string(containsString("Ilyen település nem található")))
      .andExpect(content().string(containsString("Fő utca 1.")));
  verify(profileManager, org.mockito.Mockito.never()).save(any(User.class), any());
 }
 @Test
 void providerPortalStorageFailureReturnsUnavailablePage() throws Exception {
  when(profiles.findByOwnerUserId(ownerId))
      .thenThrow(new DataAccessResourceFailureException("database unavailable"));

  mvc.perform(get("/provider/profile").with(user("provider").roles("PROVIDER")))
      .andExpect(status().isServiceUnavailable())
      .andExpect(view().name("error/service-unavailable"))
      .andExpect(content().string(containsString("A szolgáltatói adatok most nem érhetők el")));
 }
 @Test
 void patientCannotOpenProviderPortal() throws Exception {
  mvc.perform(get("/provider/profile").with(user("patient").roles("PATIENT")))
      .andExpect(status().isForbidden());
 }

}