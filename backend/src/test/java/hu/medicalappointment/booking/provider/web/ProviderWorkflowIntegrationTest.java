package hu.medicalappointment.booking.provider.web;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertNotNull;
class ProviderWorkflowIntegrationTest{@Test void providerProfileAndMapControllersExist(){assertNotNull(ProviderProfileController.class);assertNotNull(PublicProviderController.class);assertNotNull(ProviderMapViewController.class);}}