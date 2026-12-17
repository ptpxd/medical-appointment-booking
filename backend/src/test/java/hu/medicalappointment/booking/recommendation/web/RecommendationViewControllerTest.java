package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.application.NearbyRecommendations;
import hu.medicalappointment.booking.recommendation.application.RecommendAppointmentsService;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(RecommendationViewController.class)
@Import({SecurityConfiguration.class, NearbyRecommendations.class})
class RecommendationViewControllerTest {
 @Autowired private MockMvc mvc;
 @MockitoBean private RecommendAppointmentsService recommendations;
 @MockitoBean private PublicServiceCatalog catalog;
 @MockitoBean private ProviderProfileJpaRepository profiles;
 @MockitoBean private ServiceCategoryJpaRepository categories;
 @MockitoBean private AvailabilitySlotJpaRepository slots;
 @MockitoBean private SettlementDirectory settlements;

 @BeforeEach
 void knownSettlement() {
  when(settlements.resolve(org.mockito.ArgumentMatchers.anyString()))
      .thenReturn(new Settlement(1, "1011", "Budapest", "Budapest", 47.1, 19.2));
 }

 @Test
 void recommendationsPageHasUsefulEmptyState() throws Exception {
  when(catalog.findForPublishedProviders()).thenReturn(List.of());

  mvc.perform(get("/recommendations"))
      .andExpect(status().isOk())
      .andExpect(view().name("recommendations/index"))
      .andExpect(content().string(containsString("Válasszon szolgáltatást")));
 }

 @Test
 void doesNotShowRecommendationForUnpublishedProvider() throws Exception {
  UUID providerId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  UUID categoryId = UUID.randomUUID();
  UUID slotId = UUID.randomUUID();
  ServiceOffering service = new ServiceOffering(serviceId, providerId, "Kontroll", 30);
  service.setCategoryId(categoryId);
  ProviderProfile draft = new ProviderProfile(providerId, UUID.randomUUID());
  draft.update("Privát rendelő", "Leírás", null, "Budapest", 47.49, 19.04, "Europe/Budapest");
  var candidate = new AppointmentRanker.Candidate(providerId, 47.49, 19.04, slotId,
      Timestamp.from(OffsetDateTime.now().plusDays(1).toInstant()), "Közeli időpont");
  when(catalog.findForPublishedProviders()).thenReturn(List.of(service));
  when(recommendations.match(eq(Set.of(serviceId)), anyDouble(), anyDouble(), anyDouble(), isNull(), isNull()))
      .thenReturn(List.of(new RecommendAppointmentsService.Match(candidate, serviceId, 0.5)));
  when(profiles.findAllById(List.of(providerId))).thenReturn(List.of(draft));

  mvc.perform(get("/recommendations").param("categoryId", categoryId.toString()).param("search", "1").param("settlement", "Budapest"))
      .andExpect(status().isOk())
      .andExpect(content().string(not(containsString("Privát rendelő"))))
      .andExpect(content().string(containsString("Most nincs megfelelő ajánlat")));
 }

 @Test
 void linkFromProviderPagePreselectsCategoryWithoutShowingEmptyResult() throws Exception {
  UUID serviceId = UUID.randomUUID();
  UUID categoryId = UUID.randomUUID();
  ServiceOffering service = new ServiceOffering(serviceId, UUID.randomUUID(), "Kontroll", 30);
  service.setCategoryId(categoryId);
  when(catalog.findForPublishedProviders()).thenReturn(List.of(service));
  when(categories.findAllByOrderByNameAscIdAsc()).thenReturn(List.of(new ServiceCategory(categoryId, "Fogászat")));

  mvc.perform(get("/recommendations").param("serviceId", serviceId.toString()))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("selected=\"selected\">Fogászat")))
      .andExpect(content().string(not(containsString("Most nincs megfelelő ajánlat"))));
  verifyNoInteractions(recommendations);
 }

 @Test
 void recommendationStorageFailureShowsUnavailableFeedback() throws Exception {
  when(catalog.findForPublishedProviders())
      .thenThrow(new DataAccessResourceFailureException("database unavailable"));

  mvc.perform(get("/recommendations"))
      .andExpect(status().isServiceUnavailable())
      .andExpect(view().name("recommendations/index"))
      .andExpect(content().string(containsString("Az ajánlások most nem érhetők el")));
 }

 @Test
 void calendarDaysCoverWholeDaysInHungarianTime() throws Exception {
  UUID providerId = UUID.randomUUID();
  UUID serviceId = UUID.randomUUID();
  UUID categoryId = UUID.randomUUID();
  ServiceOffering service = new ServiceOffering(serviceId, providerId, "Kontroll", 30);
  service.setCategoryId(categoryId);
  when(catalog.findForPublishedProviders()).thenReturn(List.of(service));
  // Téli idő (UTC+1) kezdőnap, nyári idő (UTC+2) zárónap: a zárónap teljes egészében benne van.
  OffsetDateTime from = OffsetDateTime.parse("2027-01-15T00:00:00+01:00");
  OffsetDateTime to = OffsetDateTime.parse("2027-04-11T00:00:00+02:00");
  when(recommendations.match(Set.of(serviceId), 47.1, 19.2, 25, from, to)).thenReturn(List.of());

  mvc.perform(get("/recommendations").param("categoryId", categoryId.toString()).param("search", "1").param("settlement", "Budapest")
      .param("settlement", "Budapest").param("radiusKm", "25")
      .param("from", "2027-01-15").param("to", "2027-04-10"))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("value=\"2027-01-15\"")))
      .andExpect(content().string(containsString("Most nincs megfelelő ajánlat")));
  verify(recommendations).match(Set.of(serviceId), 47.1, 19.2, 25, from, to);
 }

 @Test
 void invalidDatesShowFeedbackWithoutSearching() throws Exception {
  UUID categoryId = UUID.randomUUID();
  ServiceOffering service = new ServiceOffering(UUID.randomUUID(), UUID.randomUUID(), "Kontroll", 30);
  service.setCategoryId(categoryId);
  when(catalog.findForPublishedProviders()).thenReturn(List.of(service));
  mvc.perform(get("/recommendations").param("categoryId", categoryId.toString()).param("search", "1").param("settlement", "Budapest")
          .param("from", "not-a-date"))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("Ellenőrizze az időszakot")));
  mvc.perform(get("/recommendations").param("categoryId", categoryId.toString()).param("search", "1").param("settlement", "Budapest")
          .param("from", "2027-02-10").param("to", "2027-02-01"))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("Ellenőrizze az időszakot")))
      .andExpect(content().string(not(containsString("Most nincs megfelelő ajánlat"))));
  verifyNoInteractions(recommendations);
 }
}
