package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(controllers = {PublicProviderViewController.class, PublicProviderController.class, ProviderMapViewController.class},
    properties = "booking.guest-bookings.enabled=true")
@Import(SecurityConfiguration.class)
class PublicProviderViewControllerTest {
 @Autowired private MockMvc mvc;
 @MockitoBean private ProviderProfileJpaRepository profiles;
 @MockitoBean private PublicServiceCatalog catalog;
 @MockitoBean private hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository categories;
 @MockitoBean private AvailabilitySlotJpaRepository availability;
 @MockitoBean private hu.medicalappointment.booking.review.application.ReviewService reviews;
 @MockitoBean private hu.medicalappointment.booking.provider.application.ManageProviderPhotos photos;

 @Test
 void homepageWelcomesVisitorAndHasSearchAction() throws Exception {
  when(profiles.findByStatus(ProviderProfile.Status.PUBLISHED)).thenReturn(List.of());
  when(catalog.findForPublishedProviders()).thenReturn(List.of());

  mvc.perform(get("/"))
      .andExpect(status().isOk())
      .andExpect(view().name("home"))
      .andExpect(content().string(containsString("Találja meg a megfelelő szakembert.")))
      .andExpect(content().string(containsString("/providers")))
      .andExpect(content().string(containsString("/js/form-feedback.js")));
 }

 @Test
 void searchMatchesServiceNameAndRendersProviderCard() throws Exception {
  UUID providerId = UUID.randomUUID();
  ProviderProfile provider = publishedProvider(providerId);
  ServiceOffering service = new ServiceOffering(UUID.randomUUID(), providerId, "Kardiológiai vizsgálat", 30);
  when(profiles.findByStatus(ProviderProfile.Status.PUBLISHED)).thenReturn(List.of(provider));
  when(catalog.findForPublishedProviders()).thenReturn(List.of(service));

  mvc.perform(get("/providers").param("q", "kardiológia"))
      .andExpect(status().isOk())
      .andExpect(view().name("providers/search"))
      .andExpect(content().string(containsString("Rendelő A")))
      .andExpect(content().string(containsString("Kardiológiai vizsgálat")));
 }

 @Test
 void apiSearchAppliesTextServiceAndDistanceFiltersAndRejectsInvalidCoordinates() throws Exception {
  UUID nearId = UUID.randomUUID(), farId = UUID.randomUUID();
  ProviderProfile near = publishedProvider(nearId), far = publishedProvider(farId);
  near.update("Közeli rendelő", null, null, "Budapest", 47.4979, 19.0402, "Europe/Budapest");
  far.update("Távoli rendelő", null, null, "Debrecen", 47.5316, 21.6273, "Europe/Budapest");
  when(profiles.findByStatus(ProviderProfile.Status.PUBLISHED)).thenReturn(List.of(near, far));
  when(catalog.findForPublishedProviders()).thenReturn(List.of(
      new ServiceOffering(UUID.randomUUID(), nearId, "Kardiológia", 30),
      new ServiceOffering(UUID.randomUUID(), farId, "Kardiológia", 30)));

  mvc.perform(get("/api/providers").param("q", "rendelő").param("service", "kardiológia")
      .param("latitude", "47.4979").param("longitude", "19.0402").param("radiusKm", "20"))
      .andExpect(status().isOk())
      .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.length()").value(1))
      .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].id").value(nearId.toString()))
      .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].ownerUserId").doesNotExist());
  mvc.perform(get("/api/providers").param("service", "neurológia"))
      .andExpect(status().isOk())
      .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.length()").value(0));
  mvc.perform(get("/api/providers").param("latitude", "47"))
      .andExpect(status().isBadRequest());
  mvc.perform(get("/api/providers").param("latitude", "NaN").param("longitude", "19"))
      .andExpect(status().isBadRequest());
 }

 @Test
 void providerDetailsShowPublishedServices() throws Exception {
  UUID providerId = UUID.randomUUID();
  ProviderProfile provider = publishedProvider(providerId);
  ServiceOffering service = new ServiceOffering(UUID.randomUUID(), providerId, "Kontroll", 20);
  when(profiles.findById(providerId)).thenReturn(java.util.Optional.of(provider));
  when(catalog.findForPublishedProvider(providerId)).thenReturn(List.of(service));

  mvc.perform(get("/providers/{providerId}", providerId))
      .andExpect(status().isOk())
      .andExpect(view().name("providers/detail"))
      .andExpect(content().string(containsString("Kontroll")));
 }

 @Test
 void detailShowsOnlyFutureOpenSlotsAndBookingAction() throws Exception {
  UUID providerId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  ProviderProfile provider = publishedProvider(providerId);
  ServiceOffering service = new ServiceOffering(serviceId, providerId, "Kontroll", 30);
  AvailabilitySlot future = new AvailabilitySlot(UUID.randomUUID(), providerId, serviceId,
      OffsetDateTime.now().plusDays(1), OffsetDateTime.now().plusDays(1).plusMinutes(30));
  AvailabilitySlot past = new AvailabilitySlot(UUID.randomUUID(), providerId, serviceId,
      OffsetDateTime.now().minusDays(1), OffsetDateTime.now().minusDays(1).plusMinutes(30));
  when(profiles.findById(providerId)).thenReturn(java.util.Optional.of(provider));
  when(catalog.findForPublishedProvider(providerId)).thenReturn(List.of(service));
  when(availability.findByProviderProfileIdAndServiceIdAndStatus(providerId, serviceId, AvailabilitySlot.Status.OPEN))
      .thenReturn(List.of(past, future));

  mvc.perform(get("/providers/{providerId}", providerId))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("Időpont lefoglalása")))
      .andExpect(content().string(containsString("Kontroll")))
      .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Ehhez a szolgáltatáshoz jelenleg nincs szabad jövőbeli időpont."))));
 }

 @Test
 void detailOmitsPastSlot() throws Exception {
  UUID providerId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  ProviderProfile provider = publishedProvider(providerId);
  ServiceOffering service = new ServiceOffering(serviceId, providerId, "Kontroll", 30);
  AvailabilitySlot past = new AvailabilitySlot(UUID.randomUUID(), providerId, serviceId,
      OffsetDateTime.now().minusDays(1), OffsetDateTime.now().minusDays(1).plusMinutes(30));
  when(profiles.findById(providerId)).thenReturn(java.util.Optional.of(provider));
  when(catalog.findForPublishedProvider(providerId)).thenReturn(List.of(service));
  when(availability.findByProviderProfileIdAndServiceIdAndStatus(providerId, serviceId, AvailabilitySlot.Status.OPEN))
      .thenReturn(List.of(past));
  String pastLabel = past.getStartsAt().atZoneSameInstant(ZoneId.of("Europe/Budapest"))
      .format(DateTimeFormatter.ofPattern("yyyy. MM. dd. HH:mm"));

  var result = mvc.perform(get("/providers/{providerId}", providerId))
      .andExpect(status().isOk())
      .andReturn();
  assertFalse(result.getResponse().getContentAsString().contains(pastLabel));
 }

 @Test
 void detailShowsCalendarWithDailyCountsAndTheChosenDaysSlotsByHour() throws Exception {
  UUID providerId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  ProviderProfile provider = publishedProvider(providerId);
  ServiceOffering service = new ServiceOffering(serviceId, providerId, "Kontroll", 30);
  OffsetDateTime feb3 = OffsetDateTime.parse("2099-02-03T09:00:00+01:00");
  OffsetDateTime feb5 = OffsetDateTime.parse("2099-02-05T14:30:00+01:00");
  AvailabilitySlot first = new AvailabilitySlot(UUID.randomUUID(), providerId, serviceId, feb3, feb3.plusMinutes(30));
  AvailabilitySlot second = new AvailabilitySlot(UUID.randomUUID(), providerId, serviceId, feb3.plusMinutes(30), feb3.plusMinutes(60));
  AvailabilitySlot other = new AvailabilitySlot(UUID.randomUUID(), providerId, serviceId, feb5, feb5.plusMinutes(30));
  when(profiles.findById(providerId)).thenReturn(java.util.Optional.of(provider));
  when(catalog.findForPublishedProvider(providerId)).thenReturn(List.of(service));
  when(availability.findByProviderProfileIdAndServiceIdAndStatus(providerId, serviceId, AvailabilitySlot.Status.OPEN))
      .thenReturn(List.of(other, second, first));

  String firstDay = mvc.perform(get("/providers/{providerId}", providerId))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  org.assertj.core.api.Assertions.assertThat(firstDay)
      .contains("2099. február")
      .contains("aria-label=\"2099. február 3., kedd, 2 szabad időpont\"")
      .contains("aria-current=\"date\"")
      .contains("09:00–10:00")
      .contains("value=\"" + first.getId() + "\"").contains("value=\"" + second.getId() + "\"")
      .doesNotContain("value=\"" + other.getId() + "\"")
      .contains("day=2099-02-05");

  String chosenDay = mvc.perform(get("/providers/{providerId}", providerId).param("day", "2099-02-05"))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  org.assertj.core.api.Assertions.assertThat(chosenDay)
      .contains("Szabad időpontok: 2099. február 5., csütörtök")
      .contains("14:00–15:00")
      .contains("value=\"" + other.getId() + "\"")
      .doesNotContain("value=\"" + first.getId() + "\"");

  mvc.perform(get("/providers/{providerId}", providerId).param("day", "nem-datum").param("month", "x"))
      .andExpect(status().isOk());
 }

 @Test
 void mapKeepsTextAddressAvailableWithoutCoordinates() throws Exception {
  UUID providerId = UUID.randomUUID();
  ProviderProfile provider = publishedProvider(providerId);
  when(profiles.findById(providerId)).thenReturn(java.util.Optional.of(provider));

  mvc.perform(get("/providers/{providerId}/map", providerId))
      .andExpect(status().isOk())
      .andExpect(view().name("providers/map"))
      .andExpect(content().string(containsString("Budapest")))
      .andExpect(content().string(containsString("a helyszín térképen nem jeleníthető meg")));
 }

 @Test
 void publicSearchStorageFailureShowsUnavailableFeedback() throws Exception {
  when(profiles.findByStatus(ProviderProfile.Status.PUBLISHED))
      .thenThrow(new DataAccessResourceFailureException("database unavailable"));

  mvc.perform(get("/providers").param("q", "kardiológia"))
      .andExpect(status().isServiceUnavailable())
      .andExpect(view().name("providers/search"))
      .andExpect(content().string(containsString("A keresés most nem érhető el")))
      .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Most nincs találat"))));
 } private ProviderProfile publishedProvider(UUID id) {
  ProviderProfile provider = new ProviderProfile(id, UUID.randomUUID());
  provider.update("Rendelő A", "Bemutatkozás", null, "Budapest", null, null, "Europe/Budapest");
  provider.publish();
  return provider;
 }

 @Test
 void emptySearchStatesDistinguishNoQueryFromNoMatch() throws Exception {
  when(profiles.findByStatus(ProviderProfile.Status.PUBLISHED)).thenReturn(java.util.List.of());

  mvc.perform(get("/providers"))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("Még nincs közzétett szakember")))
      .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Most nincs találat"))));
  mvc.perform(get("/providers").param("q", "fogászat"))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("Most nincs találat")));
 }
}
