package hu.medicalappointment.booking.booking.application;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CreateBookingServiceTest{@Test void payloadHashIsStableAndConflictExceptionCarriesAlternatives(){assertEquals(CreateBookingService.hash("slot"),CreateBookingService.hash("slot"));assertNotEquals(CreateBookingService.hash("slot"),CreateBookingService.hash("other"));var conflict=new CreateBookingService.ConflictException("conflict",java.util.List.of());assertTrue(conflict.getAlternatives().isEmpty());}}