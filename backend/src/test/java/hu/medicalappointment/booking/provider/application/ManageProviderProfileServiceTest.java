package hu.medicalappointment.booking.provider.application;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class ManageProviderProfileServiceTest{@Test void profileRejectsInvalidCoordinates(){var p=new ProviderProfile(UUID.randomUUID(),UUID.randomUUID());p.update("Provider","Desc","contact","Address",91.0,0.0,"Europe/Budapest");assertThrows(IllegalArgumentException.class,()->new ManageProviderProfileService(null).validate(p));}@Test void profileAcceptsValidIanaZone(){var p=new ProviderProfile(UUID.randomUUID(),UUID.randomUUID());p.update("Provider","Desc","contact","Address",47.5,19.0,"Europe/Budapest");assertDoesNotThrow(()->new ManageProviderProfileService(null).validate(p));}}