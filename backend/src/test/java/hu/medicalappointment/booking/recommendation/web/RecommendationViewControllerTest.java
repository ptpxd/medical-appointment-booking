package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.application.RecommendAppointmentsService;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(RecommendationViewController.class)
@Import(SecurityConfiguration.class)
class RecommendationViewControllerTest {
 @Autowired private MockMvc mvc;
 @MockitoBean private RecommendAppointmentsService recommendations;
 @MockitoBean private PublicServiceCatalog catalog;
 @MockitoBean private ProviderProfileJpaRepository profiles;
 @MockitoBean private AvailabilitySlotJpaRepository slots;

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
  UUID slotId = UUID.randomUUID();
  ServiceOffering service = new ServiceOffering(serviceId, providerId, "Kontroll", 30);
  ProviderProfile draft = new ProviderProfile(providerId, UUID.randomUUID());
  draft.update("Privát rendelő", "Leírás", null, "Budapest", 47.49, 19.04, "Europe/Budapest");
  var candidate = new AppointmentRanker.Candidate(providerId, 47.49, 19.04, slotId,
      Timestamp.from(OffsetDateTime.now().plusDays(1).toInstant()), "Közeli időpont");
  when(catalog.findForPublishedProviders()).thenReturn(List.of(service));
  when(recommendations.recommend(eq(serviceId), anyDouble(), anyDouble(), anyDouble(), isNull(), isNull()))
      .thenReturn(List.of(candidate));
  when(profiles.findById(providerId)).thenReturn(Optional.of(draft));

  mvc.perform(get("/recommendations").param("serviceId", serviceId.toString()))
      .andExpect(status().isOk())
      .andExpect(content().string(not(containsString("Privát rendelő"))))
      .andExpect(content().string(containsString("Most nincs megfelelő ajánlat")));
 }

 @Test
 void recommendationStorageFailureShowsUnavailableFeedback() throws Exception {
  when(catalog.findForPublishedProviders())
      .thenThrow(new DataAccessResourceFailureException("database unavailable"));

  mvc.perform(get("/recommendations"))
      .andExpect(status().isServiceUnavailable())
      .andExpect(view().name("recommendations/index"))
      .andExpect(content().string(containsString("Az ajánlások most nem érhetők el")));
 }}