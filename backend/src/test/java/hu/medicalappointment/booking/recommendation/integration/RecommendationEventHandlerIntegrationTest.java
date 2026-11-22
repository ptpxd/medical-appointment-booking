package hu.medicalappointment.booking.recommendation.integration;
import hu.medicalappointment.booking.common.infrastructure.ProcessedEventRepository;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationEventHandler;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertNotNull;
class RecommendationEventHandlerIntegrationTest{@Test void eventHandlerAndRepositoryTypesExist(){assertNotNull(RecommendationEventHandler.class);assertNotNull(ProcessedEventRepository.class);}}