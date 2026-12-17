package hu.medicalappointment.booking.location.domain;

/** Két földrajzi pont légvonalbeli távolsága (haversine-képlet, gömb alakú Föld, R = 6371 km). */
public final class GeoDistance {
 private static final double EARTH_RADIUS_KM = 6371;

 private GeoDistance() {}

 public static double km(double latitude1, double longitude1, double latitude2, double longitude2) {
  double toRadians = Math.PI / 180;
  double deltaLatitude = (latitude2 - latitude1) * toRadians;
  double deltaLongitude = (longitude2 - longitude1) * toRadians;
  double a = Math.sin(deltaLatitude / 2) * Math.sin(deltaLatitude / 2)
      + Math.cos(latitude1 * toRadians) * Math.cos(latitude2 * toRadians)
      * Math.sin(deltaLongitude / 2) * Math.sin(deltaLongitude / 2);
  return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
 }
}
