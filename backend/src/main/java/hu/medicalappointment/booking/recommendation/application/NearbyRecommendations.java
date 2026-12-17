package hu.medicalappointment.booking.recommendation.application;

import hu.medicalappointment.booking.catalog.application.PublicServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.common.application.FieldError;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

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

 /** Rendelőnként ennyi (legkorábbi) időpontot mutat az ajánlás (spec 013). */
 public static final int SLOTS_PER_PROVIDER = 3;

 /**
  * Egy rendelő ajánlása: a távolság, a legkorábbi legfeljebb {@value #SLOTS_PER_PROVIDER} időpont (kezdés szerint)
  * és a feltételeknek megfelelő összes szabad időpont száma.
  */
 public record ProviderRecommendation(ProviderProfile provider, double distanceKm, List<Result> slots, int totalSlots) {}

 /**
  * Ugyanaz a keresés, mint a {@link #find}, rendelőnként csoportosítva (spec 013). Sorrend: távolság, a rendelő
  * legkorábbi időpontja, a rendelő azonosítója. A szűrés, a validálás és a hibák azonosak a {@link #find}-éval.
  */
 @Transactional(readOnly = true)
 public List<ProviderRecommendation> findByProvider(UUID categoryId, String settlement, String from, String to,
     double radiusKm) {
  return groupByProvider(find(categoryId, settlement, from, to, radiusKm));
 }

 /** A rangsorolt (távolság, kezdés) időpontlistából rendelőnkénti ajánlás; a rendelőn belüli sorrend megmarad. */
 static List<ProviderRecommendation> groupByProvider(List<Result> results) {
  Map<UUID, List<Result>> byProvider = new LinkedHashMap<>();
  for (Result result : results) {
   byProvider.computeIfAbsent(result.provider().getId(), id -> new ArrayList<>()).add(result);
  }
  return byProvider.values().stream()
      .map(slots -> {
       List<Result> earliest = slots.stream().sorted(Comparator.comparing(Result::startsAt)).toList();
       return new ProviderRecommendation(earliest.get(0).provider(), earliest.get(0).distanceKm(),
           earliest.subList(0, Math.min(SLOTS_PER_PROVIDER, earliest.size())), earliest.size());
      })
      .sorted(Comparator.comparingDouble(ProviderRecommendation::distanceKm)
          .thenComparing(group -> group.slots().get(0).startsAt())
          .thenComparing(group -> group.provider().getId()))
      .toList();
 }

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

  Map<UUID, ServiceOffering> offerings = selected.stream()
      .collect(Collectors.toMap(ServiceOffering::getId, Function.identity()));
  var matches = recommendations.match(offerings.keySet(), origin.getLatitude(), origin.getLongitude(), radiusKm,
      fromTime, toTime);
  Map<UUID, ProviderProfile> providers = profiles.findAllById(
          matches.stream().map(match -> match.candidate().providerId()).distinct().toList()).stream()
      .collect(Collectors.toMap(ProviderProfile::getId, Function.identity()));
  // A sorrend a rangsorolóé (AppointmentRanker): távolság, kezdés, időpont-azonosító. A közzétételt az élő
  // ellenőrzés már biztosítja; a szűrés itt a megjelenített profiladatokra vonatkozó kiegészítő védelem.
  return matches.stream()
      .filter(match -> providers.containsKey(match.candidate().providerId())
          && providers.get(match.candidate().providerId()).getStatus() == ProviderProfile.Status.PUBLISHED)
      .map(match -> {
       ProviderProfile provider = providers.get(match.candidate().providerId());
       ServiceOffering offering = offerings.get(match.serviceId());
       return new Result(provider, offering.getId(), offering.getName(), match.candidate().slotId(),
           match.candidate().startsAt().toInstant().atZone(ZoneId.of(provider.getTimeZone())),
           match.candidate().reason(), match.distanceKm());
      })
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
