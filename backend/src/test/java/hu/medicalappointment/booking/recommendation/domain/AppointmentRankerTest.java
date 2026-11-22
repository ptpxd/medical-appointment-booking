package hu.medicalappointment.booking.recommendation.domain;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class AppointmentRankerTest{@Test void distanceAndRankingAreDeterministic(){assertEquals(0.0,AppointmentRanker.distanceKm(47.4979,19.0402,47.4979,19.0402),0.0001);var ranker=new AppointmentRanker();var candidates=List.of(new AppointmentRanker.Candidate(UUID.randomUUID(),47.5,19.05,UUID.randomUUID(),new Date(),"Közel"));assertEquals(1,ranker.rank(candidates,47.4979,19.0402).size());}}