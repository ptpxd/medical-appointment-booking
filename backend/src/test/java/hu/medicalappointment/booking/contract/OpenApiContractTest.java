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
