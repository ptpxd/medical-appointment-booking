package hu.medicalappointment.booking.recommendation.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Az ajánlási olvasómodell időszakos teljes újraépítése, az üzenetsortól függetlenül. Pótolja azokat a változásokat,
 * amelyekről nem érkezik esemény (pl. lejárt, megerősítetlen foglalás miatt felszabaduló időpont).
 */
@Component
public class RecommendationProjectionScheduler {
 private static final Logger log = LoggerFactory.getLogger(RecommendationProjectionScheduler.class);
 private final RecommendationProjection projection;

 public RecommendationProjectionScheduler(RecommendationProjection projection) {
  this.projection = projection;
 }

 @Scheduled(fixedDelayString = "${booking.recommendations.rebuild-delay-ms:30000}",
     initialDelayString = "${booking.recommendations.initial-delay-ms:10000}")
 public void rebuild() {
  try {
   projection.rebuild();
  } catch (DataAccessException exception) {
   log.error("Az ajánlási olvasómodell újraépítése nem sikerült; a következő futás újrapróbálja.", exception);
  }
 }
}
