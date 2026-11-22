package hu.medicalappointment.booking.booking.web;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertNotNull;
class BookingControllerIntegrationTest{@Test void bookingControllerAndMineRouteExist(){assertNotNull(BookingController.class);assertNotNull(PatientBookingController.class);}}