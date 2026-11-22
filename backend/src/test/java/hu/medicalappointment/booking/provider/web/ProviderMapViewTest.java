package hu.medicalappointment.booking.provider.web;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.assertTrue;
class ProviderMapViewTest{@Test void mapTemplateAndScriptExist(){assertTrue(Files.isRegularFile(Path.of("src/main/resources/templates/providers/map.html")));assertTrue(Files.isRegularFile(Path.of("src/main/resources/static/js/provider-map.js")));}}