package hu.medicalappointment.booking.provider.application;

import hu.medicalappointment.booking.common.application.ProviderOfferChanged;
import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A mentés a tárolt profilba másolja az adatokat; a térképen megjelölt pontos hely nem veszhet el (spec 011). A portál
 * és a gépi felület közös szabálya (saveDetails, spec 012): településlista, legfeljebb 25 km-es jelölő.
 */
class ProfileLocationSaveTest {
 private final ProviderProfileJpaRepository profiles = mock(ProviderProfileJpaRepository.class);
 private final SettlementDirectory settlements = mock(SettlementDirectory.class);
 private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
 private final ManageProviderProfileService service = new ManageProviderProfileService(profiles, settlements, events);
 private static final Settlement DEBRECEN = new Settlement(7, "4024", "Debrecen", "Hajdú-Bihar", 47.5333, 21.6333);
 private final UUID ownerId = UUID.randomUUID();
 private final UUID profileId = UUID.randomUUID();

 private User owner() {
  User user = mock(User.class);
  when(user.getId()).thenReturn(ownerId);
  return user;
 }

 private ProviderProfile edited() {
  var profile = new ProviderProfile(profileId, ownerId);
  profile.update("Rendelő", null, null, "4024 Debrecen, Kossuth utca 49.", 47.5333, 21.6333, "Europe/Budapest");
  profile.locate(7, "Kossuth utca 49.", "4024 Debrecen, Kossuth utca 49.", 47.5333, 21.6333);
  return profile;
 }

 @Test
 void pinnedLocationSurvivesCopyIntoStoredProfile() {
  var stored = new ProviderProfile(profileId, ownerId);
  when(profiles.findForUpdate(profileId)).thenReturn(Optional.of(stored));
  var profile = edited();
  profile.pinpoint(47.528901, 21.625402);

  ProviderProfile saved = service.save(owner(), profile);

  assertThat(saved.isLocationPrecise()).isTrue();
  assertThat(saved.getLatitude()).isEqualTo(47.528901);
  assertThat(saved.getLongitude()).isEqualTo(21.625402);
  assertThat(saved.getSettlementId()).isEqualTo(7);
 }

 @Test
 void removingThePinFallsBackToTheSettlementCentre() {
  var stored = new ProviderProfile(profileId, ownerId);
  stored.locate(7, "Kossuth utca 49.", "4024 Debrecen, Kossuth utca 49.", 47.5333, 21.6333);
  stored.pinpoint(47.528901, 21.625402);
  when(profiles.findForUpdate(profileId)).thenReturn(Optional.of(stored));

  ProviderProfile saved = service.save(owner(), edited());

  assertThat(saved.isLocationPrecise()).isFalse();
  assertThat(saved.getLatitude()).isEqualTo(47.5333);
 }

 private void existingProfile(ProviderProfile stored) {
  when(profiles.findByOwnerUserId(ownerId)).thenReturn(List.of(stored));
  when(profiles.findForUpdate(profileId)).thenReturn(Optional.of(stored));
  when(settlements.resolve("Debrecen")).thenReturn(DEBRECEN);
 }

 private static ManageProviderProfileService.ProfileDetails details(Double latitude, Double longitude) {
  return new ManageProviderProfileService.ProfileDetails("Rendelő", null, null, "Debrecen", " Kossuth utca 49. ",
      latitude, longitude);
 }

 @Test
 void saveDetailsBuildsTheAddressFromSettlementAndStreetAndAnnouncesTheChange() {
  var stored = new ProviderProfile(profileId, ownerId);
  existingProfile(stored);

  ProviderProfile saved = service.saveDetails(owner(), details(null, null));

  assertThat(saved.getAddress()).isEqualTo("4024 Debrecen, Kossuth utca 49.");
  assertThat(saved.getStreetAddress()).isEqualTo("Kossuth utca 49.");
  assertThat(saved.getLatitude()).isEqualTo(47.5333);
  assertThat(saved.isLocationPrecise()).isFalse();
  assertThat(saved.getTimeZone()).isEqualTo("Europe/Budapest");
  verify(events).publishEvent(new ProviderOfferChanged(profileId));
 }

 @Test
 void saveDetailsAcceptsAPinWithinTwentyFiveKilometres() {
  var stored = new ProviderProfile(profileId, ownerId);
  existingProfile(stored);

  ProviderProfile saved = service.saveDetails(owner(), details(47.528901, 21.625402));

  assertThat(saved.isLocationPrecise()).isTrue();
  assertThat(saved.getLatitude()).isEqualTo(47.528901);
 }

 @Test
 void saveDetailsRejectsAFarOrHalfGivenPinWithoutChangingTheProfile() {
  var stored = new ProviderProfile(profileId, ownerId);
  existingProfile(stored);

  assertThatThrownBy(() -> service.saveDetails(owner(), details(47.4979, 19.0402))) // Budapest: ~194 km
      .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("25 km");
  assertThatThrownBy(() -> service.saveDetails(owner(), details(47.53, null)))
      .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("szélességet és a hosszúságot");

  assertThat(stored.getAddress()).isNull();
  verify(events, never()).publishEvent(any(Object.class));
 }
}
