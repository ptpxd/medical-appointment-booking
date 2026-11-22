package hu.medicalappointment.booking.contract;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class OpenApiContractTest{@Test void openApiContractExists(){assertTrue(Files.isRegularFile(Paths.get("../specs/001-medical-appointment-booking/contracts/openapi.yaml")));}}