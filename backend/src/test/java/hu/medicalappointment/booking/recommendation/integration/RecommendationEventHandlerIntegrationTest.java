package hu.medicalappointment.booking.recommendation.integration;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationEventHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A foglalási események feldolgozása az ajánlási olvasómodellben (spec 012, US4): idempotencia, frissítés, újraépítés. */
@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@Testcontainers(disabledWithoutDocker = true)
class RecommendationEventHandlerIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired RecommendationEventHandler handler;
 @Autowired JdbcTemplate jdbc;
 @MockitoBean OutboxPublisher outbox;

 record Fixture(UUID profile, UUID service, UUID openSlot, UUID bookedSlot, UUID booking) {}

 Fixture provider(String status) {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID();
  UUID openSlot = UUID.randomUUID(), bookedSlot = UUID.randomUUID(), booking = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,latitude,longitude) VALUES (?,?,?,'Esemény rendelő',47.5,19.0)",
      profile, owner, status);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,?)", service, "Esemény " + service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Vizsgálat',30,'ACTIVE',?)",
      service, profile, service);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).truncatedTo(ChronoUnit.HOURS);
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,?,?,'OPEN'),(?,?,?,?,?,'BOOKED')",
      openSlot, profile, service, start, start.plusMinutes(30),
      bookedSlot, profile, service, start.plusHours(1), start.plusHours(1).plusMinutes(30));
  jdbc.update("""
      INSERT INTO booking(id,provider_profile_id,service_id,availability_slot_id,starts_at,ends_at,status,idempotency_key,
        payload_hash,guest_name,guest_email,privacy_accepted_at)
      VALUES (?,?,?,?,?,?,'CONFIRMED',?,'hash','Vendég',?,now())
      """, booking, profile, service, bookedSlot, start.plusHours(1), start.plusHours(1).plusMinutes(30), UUID.randomUUID(),
      "vendeg-" + booking + "@example.test");
  return new Fixture(profile, service, openSlot, bookedSlot, booking);
 }

 boolean inReadModel(UUID slot) {
  return jdbc.queryForObject("SELECT count(*) FROM recommendation_slot WHERE id=?", Integer.class, slot) == 1;
 }

 @Test
 void eventRefreshesTheProviderOnceFromTheCurrentState() {
  var fixture = provider("PUBLISHED");
  UUID event = UUID.randomUUID();

  assertThat(handler.handle(event, fixture.booking(), "BookingConfirmed")).isTrue();
  assertThat(inReadModel(fixture.openSlot())).isTrue();
  assertThat(inReadModel(fixture.bookedSlot())).isFalse();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_projection WHERE provider_profile_id=?",
      Integer.class, fixture.profile())).isEqualTo(1);

  // Ugyanaz az esemény újra: nem dolgozzuk fel még egyszer (a közben lezárt időpont csak egy új eseménnyel tűnik el).
  jdbc.update("UPDATE availability_slot SET status='CLOSED' WHERE id=?", fixture.openSlot());
  assertThat(handler.handle(event, fixture.booking(), "BookingConfirmed")).isFalse();
  assertThat(inReadModel(fixture.openSlot())).isTrue();
  assertThat(handler.handle(UUID.randomUUID(), fixture.booking(), "BookingCancelled")).isTrue();
  assertThat(inReadModel(fixture.openSlot())).isFalse();
 }

 @Test
 void unknownEventTypeOrBookingIsRejectedWithoutMarkingTheEventProcessed() {
  var fixture = provider("PUBLISHED");
  UUID event = UUID.randomUUID();
  assertThatThrownBy(() -> handler.handle(event, fixture.booking(), "BookingRequested"))
      .isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> handler.handle(event, UUID.randomUUID(), "BookingConfirmed"))
      .isInstanceOf(IllegalArgumentException.class);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE event_id=?", Integer.class, event)).isZero();
 }

 @Test
 void rebuildContainsOnlyPublishedProvidersActiveServicesAndOpenFutureSlots() {
  var published = provider("PUBLISHED");
  var draft = provider("DRAFT");
  var inactive = provider("PUBLISHED");
  jdbc.update("UPDATE service_offering SET status='INACTIVE' WHERE id=?", inactive.service());

  handler.rebuild();

  assertThat(inReadModel(published.openSlot())).isTrue();
  assertThat(inReadModel(published.bookedSlot())).isFalse();
  assertThat(inReadModel(draft.openSlot())).isFalse();
  assertThat(inReadModel(inactive.openSlot())).isFalse();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_projection WHERE provider_profile_id=?",
      Integer.class, draft.profile())).isZero();
 }
}
