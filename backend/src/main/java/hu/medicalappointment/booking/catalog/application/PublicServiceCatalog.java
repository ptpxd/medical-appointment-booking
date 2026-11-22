package hu.medicalappointment.booking.catalog.application;

import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class PublicServiceCatalog {
 private final ServiceOfferingJpaRepository services;
 private final ProviderProfileJpaRepository profiles;

 public PublicServiceCatalog(ServiceOfferingJpaRepository services, ProviderProfileJpaRepository profiles) {
  this.services = services;
  this.profiles = profiles;
 }

 public List<ServiceOffering> findForPublishedProviders() {
  List<UUID> providerIds = profiles.findByStatus(ProviderProfile.Status.PUBLISHED)
      .stream()
      .map(ProviderProfile::getId)
      .toList();
  if (providerIds.isEmpty()) return List.of();
  return services.findByProviderProfileIdInAndStatus(providerIds, ServiceOffering.Status.ACTIVE);
 }

 public List<ServiceOffering> findForPublishedProvider(UUID providerId) {
  boolean published = profiles.findById(providerId)
      .filter(profile -> profile.getStatus() == ProviderProfile.Status.PUBLISHED)
      .isPresent();
  if (!published) return List.of();
  return services.findByProviderProfileIdInAndStatus(List.of(providerId), ServiceOffering.Status.ACTIVE);
 }
}