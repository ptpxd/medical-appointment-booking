package hu.medicalappointment.booking.catalog.application;

import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicServiceCatalogTest {
 @Mock private ServiceOfferingJpaRepository services;
 @Mock private ProviderProfileJpaRepository profiles;

 @Test
 void listsActiveServicesOnlyForPublishedProviders() {
  UUID providerId = UUID.randomUUID();
  ProviderProfile published = profile(providerId, true);
  ServiceOffering service = new ServiceOffering(UUID.randomUUID(), providerId, "Vizsgálat", 30);
  when(profiles.findByStatus(ProviderProfile.Status.PUBLISHED)).thenReturn(List.of(published));
  when(services.findByProviderProfileIdInAndStatus(List.of(providerId), ServiceOffering.Status.ACTIVE))
      .thenReturn(List.of(service));

  assertEquals(List.of(service), new PublicServiceCatalog(services, profiles).findForPublishedProviders());
 }

 @Test
 void doesNotQueryServicesWhenThereAreNoPublishedProviders() {
  when(profiles.findByStatus(ProviderProfile.Status.PUBLISHED)).thenReturn(List.of());

  assertTrue(new PublicServiceCatalog(services, profiles).findForPublishedProviders().isEmpty());
  verifyNoInteractions(services);
 }

 @Test
 void doesNotExposeServicesForDraftProvider() {
  UUID providerId = UUID.randomUUID();
  when(profiles.findById(providerId)).thenReturn(Optional.of(profile(providerId, false)));

  assertTrue(new PublicServiceCatalog(services, profiles).findForPublishedProvider(providerId).isEmpty());
  verifyNoInteractions(services);
 }

 private ProviderProfile profile(UUID id, boolean published) {
  ProviderProfile profile = new ProviderProfile(id, UUID.randomUUID());
  profile.update("Rendelő", null, null, "Budapest", null, null, "Europe/Budapest");
  if (published) profile.publish();
  return profile;
 }
}