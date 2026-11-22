package hu.medicalappointment.booking.availability.application;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class ProviderTimeZoneTest{@Test void budapestWinterAndSummerOffsetsDiffer(){var z=ZoneId.of("Europe/Budapest");assertEquals(ZoneOffset.ofHours(1),z.getRules().getOffset(Instant.parse("2026-01-15T12:00:00Z")));assertEquals(ZoneOffset.ofHours(2),z.getRules().getOffset(Instant.parse("2026-07-15T12:00:00Z")));}}