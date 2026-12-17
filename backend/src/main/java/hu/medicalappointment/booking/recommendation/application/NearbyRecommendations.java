package hu.medicalappointment.booking.recommendation.application;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.common.application.FieldError;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Ajánlott időpontok ellátáskategória, kiinduló település és naptári időszak alapján. A weboldal és a gépi felület
 * is ezt használja, így a két felület ugyanazt az eredményt adja. Az időszak naptári napokban értendő: a kezdőnap
 * 0:00-tól a zárónap végéig, magyarországi idő szerint, legfeljebb {@value #MAX_WINDOW_DAYS} nap.
 */
@Service
public class NearbyRecommendations {
 public static final ZoneId SEARCH_ZONE = ZoneId.of("Europe/Budapest");
 public static final int MAX_WINDOW_DAYS = 366;
 static final String CATEGORY_MESSAGE = "Válasszon egy ellátáskategóriát az ajánlások megtekintéséhez.";
 static final String PERIOD_MESSAGE =
     "Ellenőrizze az időszakot: a záró nap nem lehet a kezdő nap előtt, és legfeljebb egy év választható.";

 private final RecommendAppointmentsService recommendations;
 private final PublicServiceCatalog catalog;
 private final ProviderProfileJpaRepository profiles;
 private final SettlementDirectory settlements;

 public NearbyRecommendations(RecommendAppointmentsService recommendations, PublicServiceCatalog catalog,
     ProviderProfileJpaRepository profiles, SettlementDirectory settlements) {
  this.recommendations = recommendations;
  this.catalog = catalog;
  this.profiles = profiles;
  this.settlements = settlements;
 }

 public record Result(ProviderProfile provider, UUID serviceId, String serviceName, UUID slotId,
     ZonedDateTime startsAt, String reason, double distanceKm) {}

 /** Hibás keresési feltétel, mezőnkénti magyar üzenettel; az első hiba a legfontosabb. */
 public static class InvalidQueryException extends RuntimeException {
  private final List<FieldError> errors;

  InvalidQueryException(List<FieldError> errors) {
   super(errors.get(0).message());
   this.errors = List.copyOf(errors);
  }

  public List<FieldError> getErrors() { return errors; }
 }

 @Transactional(readOnly = true)
 public List<Result> find(UUID categoryId, String settlement, String from, String to, double radiusKm) {
  List<FieldError> errors = new ArrayList<>();
  List<ServiceOffering> selected = categoryId == null ? List.of() : catalog.findForPublishedProviders().stream()
      .filter(service -> categoryId.equals(service.getCategoryId())).toList();
  if (selected.isEmpty()) errors.add(new FieldError("categoryId", CATEGORY_MESSAGE));
  Settlement origin = null;
  try {
   origin = settlements.resolve(settlement);
  } catch (IllegalArgumentException exception) {
   errors.add(new FieldError("settlement", exception.getMessage()));
  }
  OffsetDateTime fromTime = null;
  OffsetDateTime toTime = null;
  try {
   fromTime = startOfDay(from);
  } catch (DateTimeParseException exception) {
   errors.add(new FieldError("from", PERIOD_MESSAGE));
  }
  try {
   toTime = endOfDay(to);
  } catch (DateTimeParseException exception) {
   errors.add(new FieldError("to", PERIOD_MESSAGE));
  }
  if (fromTime != null && toTime != null
      && (!fromTime.isBefore(toTime) || fromTime.plusDays(MAX_WINDOW_DAYS).isBefore(toTime))) {
   errors.add(new FieldError("to", PERIOD_MESSAGE));
  }
  if (!errors.isEmpty()) throw new InvalidQueryException(errors);

  double latitude = origin.getLatitude();
  double longitude = origin.getLongitude();
  OffsetDateTime windowStart = fromTime;
  OffsetDateTime windowEnd = toTime;
  return selected.stream()
      .flatMap(offering -> recommendations.recommend(offering.getId(), latitude, longitude, radiusKm, windowStart, windowEnd)
          .stream()
          .flatMap(candidate -> profiles.findById(candidate.providerId())
              .filter(provider -> provider.getStatus() == ProviderProfile.Status.PUBLISHED
                  && provider.getLatitude() != null && provider.getLongitude() != null
                  && Double.compare(provider.getLatitude(), candidate.latitude()) == 0
                  && Double.compare(provider.getLongitude(), candidate.longitude()) == 0)
              .map(provider -> new Result(provider, offering.getId(), offering.getName(), candidate.slotId(),
                  candidate.startsAt().toInstant().atZone(ZoneId.of(provider.getTimeZone())), candidate.reason(),
                  AppointmentRanker.distanceKm(latitude, longitude, provider.getLatitude(), provider.getLongitude())))
              .stream()))
      .sorted(Comparator.comparingDouble(Result::distanceKm).thenComparing(Result::startsAt))
      .toList();
 }

 static OffsetDateTime startOfDay(String date) {
  if (date == null || date.isBlank()) return null;
  return LocalDate.parse(date).atStartOfDay(SEARCH_ZONE).toOffsetDateTime();
 }

 static OffsetDateTime endOfDay(String date) {
  if (date == null || date.isBlank()) return null;
  return LocalDate.parse(date).plusDays(1).atStartOfDay(SEARCH_ZONE).toOffsetDateTime();
 }
}
