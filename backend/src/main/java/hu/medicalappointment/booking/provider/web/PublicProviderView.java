package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.provider.domain.ProviderPhoto;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.review.application.ReviewService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Egy közzétett szakember nyilvános adatai a gépi felületen. Szándékosan nem az entitás: belső mezők
 * (állapot, időzóna, fiók- és településazonosító) nem kerülhetnek a válaszba. A {@code bookingEnabled} azt mondja meg,
 * hogy az online (e-mailes) foglalás és véleményírás be van-e kapcsolva; kikapcsolva az időpontok csak tájékoztatók.
 * A {@code locationPrecise} hamis, ha a koordináta csak a település középpontja (a szolgáltató nem jelölte meg a helyet).
 */
public record PublicProviderView(UUID id, String name, String description, String publicContact, String address,
    Double latitude, Double longitude, Rating rating, List<Service> services, List<Photo> photos,
    boolean bookingEnabled, boolean locationPrecise) {

 public record Rating(BigDecimal average, long total) {}

 public record Service(UUID id, String name, Integer durationMinutes, UUID categoryId, String categoryName) {}

 public record Photo(UUID id, String caption, String url) {}

 /**
  * @param categoryNames kategórianevek azonosító szerint
  * @param photoBaseUrl  a kérés alapcíme (pl. {@code http://localhost:8080}); a fotó URL-je ehhez képest abszolút
  */
 static PublicProviderView of(ProviderProfile profile, List<ServiceOffering> offerings, Map<UUID, String> categoryNames,
     ReviewService.RatingView rating, List<ProviderPhoto> photos, String photoBaseUrl,
     boolean bookingEnabled) {
  List<Service> services = offerings.stream()
      .sorted(Comparator.comparing(ServiceOffering::getName, String.CASE_INSENSITIVE_ORDER))
      .map(offering -> new Service(offering.getId(), offering.getName(), offering.getDurationMinutes(),
          offering.getCategoryId(), categoryNames.get(offering.getCategoryId())))
      .toList();
  List<Photo> photoViews = photos.stream()
      .map(photo -> new Photo(photo.getId(), photo.getCaption(),
          photoBaseUrl + "/providers/" + profile.getId() + "/photos/" + photo.getId()))
      .toList();
  Rating ratingView = rating == null || rating.total() == 0 ? null
      : new Rating(BigDecimal.valueOf(rating.average()).setScale(1, RoundingMode.HALF_UP), rating.total());
  return new PublicProviderView(profile.getId(), profile.getDisplayName(), profile.getDescription(),
      profile.getPublicContact(), profile.getAddress(), profile.getLatitude(), profile.getLongitude(), ratingView,
      services, photoViews, bookingEnabled, profile.isLocationPrecise());
 }
}
