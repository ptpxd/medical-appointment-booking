package hu.medicalappointment.booking.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiContractTest {
 @Test
 void documentedSchemasMatchSerializedApiModels() throws Exception {
  LoaderOptions options = new LoaderOptions();
  options.setAllowDuplicateKeys(false);
  ObjectMapper json = Jackson2ObjectMapperBuilder.json().build();
  JsonNode contract;
  try (var reader = Files.newBufferedReader(Path.of("..", "specs", "001-medical-appointment-booking", "contracts", "openapi.yaml"))) {
   contract = json.valueToTree(new Yaml(new SafeConstructor(options)).load(reader));
  }
  assertThat(contract.path("openapi").asText()).isEqualTo("3.1.0");
  assertThat(contract.at("/paths/~1api~1providers/get/responses/200/content/application~1json/schema/type").asText())
      .isEqualTo("array");
  assertThat(contract.at("/paths/~1api~1provider~1availability~1{slotId}/delete/parameters").toString())
      .contains("profileId");

  UUID id = UUID.randomUUID();
  OffsetDateTime start = OffsetDateTime.now().plusDays(1);
  ProviderProfile profile = new ProviderProfile(id, UUID.randomUUID());
  profile.update("Test", null, null, "Address", 47.0, 19.0, "Europe/Budapest");
  profile.publish();
  ServiceOffering offering = new ServiceOffering(id, id, "Test", 30);
  offering.setCategoryId(id);
  checkFields(contract, json, "ProviderSummary", profile);
  checkFields(contract, json, "ServiceOffering", offering);
  checkFields(contract, json, "AvailabilitySlot", new AvailabilitySlot(id, id, id, start, start.plusMinutes(30)));
  checkFields(contract, json, "Booking", new Booking(id, id, id, id, id, start, start.plusMinutes(30), id, "hash"));
  checkFields(contract, json, "Recommendation", new AppointmentRanker.Candidate(id, 47.0, 19.0, id, new Date(), "reason"));
 }

 /** A mobilkliens publikus API-szerződése (spec 009) egyezik a ténylegesen szerializált DTO-kkal. */
 @Test
 void publicApiSchemasMatchSerializedViews() throws Exception {
  LoaderOptions options = new LoaderOptions();
  options.setAllowDuplicateKeys(false);
  ObjectMapper json = Jackson2ObjectMapperBuilder.json().build();
  JsonNode contract;
  try (var reader = Files.newBufferedReader(Path.of("..", "specs", "009-mobile-api-reschedule", "contracts", "public-api.yaml"))) {
   contract = json.valueToTree(new Yaml(new SafeConstructor(options)).load(reader));
  }
  UUID id = UUID.randomUUID();
  OffsetDateTime start = OffsetDateTime.now().plusDays(1);
  ProviderProfile profile = new ProviderProfile(id, UUID.randomUUID());
  profile.update("Dr. Teszt", null, null, "Cím", 47.0, 19.0, "Europe/Budapest");
  ServiceOffering offering = new ServiceOffering(id, id, "Kontroll", 30);
  Booking booking = Booking.guestRequest(id, "Teszt Elek", "elek@example.test", id, id, id, start, start.plusMinutes(30),
      id, "hash", OffsetDateTime.now(), OffsetDateTime.now().plusMinutes(30));
  var view = hu.medicalappointment.booking.booking.web.GuestBookingView.of(booking, profile, offering, OffsetDateTime.now());
  checkFields(contract, json, "GuestBooking", view);
  checkFields(contract, json, "Slot", new hu.medicalappointment.booking.common.web.ApiProblemHandler.SlotView(id, id, start, start));
  checkFields(contract, json, "PublicService",
      new hu.medicalappointment.booking.catalog.web.PublicServiceController.PublicService(id, "Kontroll", null, 30, "Belgyógyászat"));
  checkFields(contract, json, "BookingRequestAccepted",
      new hu.medicalappointment.booking.booking.web.GuestBookingApiController.BookingRequestAccepted(id, Booking.Status.PENDING_CONFIRMATION, start, 30));
  checkFields(contract, json, "ReviewList", new hu.medicalappointment.booking.review.web.ReviewApiController.ReviewList(null, 0, java.util.List.of()));
 }

 /** A páciensalkalmazás kiegészítései (spec 010): nyilvános szakembernézet, kategória, ajánlás. */
 @Test
 void patientAppSchemasMatchSerializedViews() throws Exception {
  LoaderOptions options = new LoaderOptions();
  options.setAllowDuplicateKeys(false);
  ObjectMapper json = Jackson2ObjectMapperBuilder.json().build();
  JsonNode contract;
  try (var reader = Files.newBufferedReader(Path.of("..", "specs", "010-expo-patient-app", "contracts", "public-api-additions.yaml"))) {
   contract = json.valueToTree(new Yaml(new SafeConstructor(options)).load(reader));
  }
  UUID id = UUID.randomUUID();
  var view = new hu.medicalappointment.booking.provider.web.PublicProviderView(id, "Dr. Teszt", "Leírás", "+36 1",
      "Cím", 47.0, 19.0, new hu.medicalappointment.booking.provider.web.PublicProviderView.Rating(java.math.BigDecimal.ONE, 1),
      java.util.List.of(new hu.medicalappointment.booking.provider.web.PublicProviderView.Service(id, "Kontroll", 30, id, "Fogászat")),
      java.util.List.of(new hu.medicalappointment.booking.provider.web.PublicProviderView.Photo(id, null, "http://x/y")), true, true);
  checkFields(contract, json, "PublicProviderView", view);
  JsonNode serialized = json.valueToTree(view);
  JsonNode schema = contract.at("/components/schemas/PublicProviderView/properties");
  serialized.path("services").get(0).fieldNames().forEachRemaining(field ->
      assertThat(schema.at("/services/items/properties").has(field)).as("service field " + field).isTrue());
  serialized.path("photos").get(0).fieldNames().forEachRemaining(field ->
      assertThat(schema.at("/photos/items/properties").has(field)).as("photo field " + field).isTrue());
  serialized.path("rating").fieldNames().forEachRemaining(field ->
      assertThat(schema.at("/rating/properties").has(field)).as("rating field " + field).isTrue());
  checkFields(contract, json, "PublicCategory",
      new hu.medicalappointment.booking.catalog.web.PublicCategoryController.PublicCategory(id, "Fogászat"));
  checkFields(contract, json, "NearbyRecommendation",
      new hu.medicalappointment.booking.recommendation.web.RecommendationController.NearbyRecommendation(id, "Dr. Teszt",
          "Cím", id, "Kontroll", id, OffsetDateTime.now(), java.math.BigDecimal.TEN));
 }

 /** Ajánlás rendelőnként (spec 013): a csoportosított válasz és az időpont mezői egyeznek a szerződéssel. */
 @Test
 void groupedRecommendationSchemaMatchesSerializedView() throws Exception {
  LoaderOptions options = new LoaderOptions();
  options.setAllowDuplicateKeys(false);
  ObjectMapper json = Jackson2ObjectMapperBuilder.json().build();
  JsonNode contract;
  try (var reader = Files.newBufferedReader(Path.of("..", "specs", "013-recommendation-provider-cards", "contracts", "nearby-providers.yaml"))) {
   contract = json.valueToTree(new Yaml(new SafeConstructor(options)).load(reader));
  }
  UUID id = UUID.randomUUID();
  var slot = new hu.medicalappointment.booking.recommendation.web.RecommendationController.RecommendedSlot(id, id, "Kontroll", OffsetDateTime.now());
  checkFields(contract, json, "RecommendedSlot", slot);
  checkFields(contract, json, "NearbyProviderRecommendation",
      new hu.medicalappointment.booking.recommendation.web.RecommendationController.NearbyProviderRecommendation(id, "Dr. Teszt",
          "Cím", java.math.BigDecimal.TEN, 5, java.util.List.of(slot)));
 }

 private void checkFields(JsonNode contract, ObjectMapper json, String schemaName, Object value) {
  JsonNode schema = contract.at("/components/schemas/" + schemaName);
  JsonNode actual = json.valueToTree(value);
  assertThat(schema.isObject()).as(schemaName).isTrue();
  schema.path("required").forEach(field ->
      assertThat(actual.has(field.asText())).as(schemaName + " required field " + field.asText()).isTrue());
  actual.fieldNames().forEachRemaining(field ->
      assertThat(schema.path("properties").has(field)).as(schemaName + " undocumented field " + field).isTrue());
 }
}
