package hu.medicalappointment.booking.recommendation.infrastructure;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Az ajánlás olvasómodellje (spec 012): szolgáltatónként a közzétett profil adatai (`recommendation_projection`)
 * és a szabad jövőbeli időpontok (`recommendation_slot`). Származtatott adat, amelyet a szolgáltatói műveletek
 * után, a foglalási eseményekből és időszakos teljes újraépítéssel tartunk karban, ezért rövid ideig lemaradhat.
 * Emiatt az ajánlás a jelölteket innen választja, de a végleges listát mindig az élő táblákon ellenőrzi
 * ({@link #bookable}): foglalt, lezárt vagy már nem közzétett időpont soha nem kerül az eredménybe.
 */
@Component
public class RecommendationProjection {
 private static final String PROFILE_ROWS = """
     INSERT INTO recommendation_projection(provider_profile_id,display_name,address,latitude,longitude,time_zone,refreshed_at)
     SELECT id,display_name,address,latitude,longitude,time_zone,now()
     FROM provider_profile WHERE status='PUBLISHED'
     """;
 private static final String SLOT_ROWS = """
     INSERT INTO recommendation_slot(id,provider_profile_id,service_id,starts_at,ends_at)
     SELECT a.id,a.provider_profile_id,a.service_id,a.starts_at,a.ends_at
     FROM availability_slot a JOIN provider_profile p ON p.id=a.provider_profile_id
     JOIN service_offering s ON s.id=a.service_id AND s.provider_profile_id=p.id
     WHERE a.status='OPEN' AND a.starts_at > now() AND p.status='PUBLISHED' AND s.status='ACTIVE'
     """;

 private final NamedParameterJdbcTemplate jdbc;

 public RecommendationProjection(NamedParameterJdbcTemplate jdbc) {
  this.jdbc = jdbc;
 }

 /** Élő ellenőrzés után foglalható időpont, a rendelő aktuális koordinátájával. */
 public record BookableSlot(UUID slotId, UUID providerProfileId, UUID serviceId, OffsetDateTime startsAt,
     double latitude, double longitude) {}

 /** Egy szolgáltató sorainak újraszámolása a forrástáblákból. */
 @Transactional
 public void refresh(UUID providerProfileId) {
  lock();
  var provider = new MapSqlParameterSource("provider", providerProfileId);
  jdbc.update("DELETE FROM recommendation_slot WHERE provider_profile_id=:provider", provider);
  jdbc.update("DELETE FROM recommendation_projection WHERE provider_profile_id=:provider", provider);
  jdbc.update(PROFILE_ROWS + " AND id=:provider", provider);
  jdbc.update(SLOT_ROWS + " AND p.id=:provider", provider);
 }

 /** A teljes olvasómodell újraépítése (pótolja a kimaradt vagy késő eseményeket). */
 @Transactional
 public void rebuild() {
  lock();
  var none = new MapSqlParameterSource();
  jdbc.update("DELETE FROM recommendation_slot", none);
  jdbc.update("DELETE FROM recommendation_projection", none);
  jdbc.update(PROFILE_ROWS, none);
  jdbc.update(SLOT_ROWS, none);
 }

 /** Jelölt időpontok az olvasómodellből: a megadott szolgáltatások [lower, upper] időablakba eső, jövőbeli időpontjai. */
 @Transactional(readOnly = true)
 public List<UUID> candidateSlotIds(Collection<UUID> serviceIds, OffsetDateTime lower, OffsetDateTime upper,
     OffsetDateTime now) {
  if (serviceIds.isEmpty()) return List.of();
  return jdbc.queryForList("""
      SELECT s.id FROM recommendation_slot s
      JOIN recommendation_projection p ON p.provider_profile_id = s.provider_profile_id
      WHERE s.service_id IN (:services) AND s.starts_at >= :lower AND s.ends_at <= :upper AND s.starts_at > :now
      """, new MapSqlParameterSource("services", serviceIds).addValue("lower", lower).addValue("upper", upper)
      .addValue("now", now), UUID.class);
 }

 /**
  * A jelöltek közül azok, amelyek az élő adatok szerint most is foglalhatók: szabad, jövőbeli, az időablakba esik,
  * a szolgáltatás aktív és a szolgáltatóé, a profil közzétett és van koordinátája.
  */
 @Transactional(readOnly = true)
 public List<BookableSlot> bookable(Collection<UUID> slotIds, OffsetDateTime lower, OffsetDateTime upper,
     OffsetDateTime now) {
  if (slotIds.isEmpty()) return List.of();
  return jdbc.query("""
      SELECT a.id, a.provider_profile_id, a.service_id, a.starts_at, p.latitude, p.longitude
      FROM availability_slot a
      JOIN provider_profile p ON p.id = a.provider_profile_id
      JOIN service_offering s ON s.id = a.service_id AND s.provider_profile_id = p.id
      WHERE a.id IN (:slots) AND a.status = 'OPEN' AND a.starts_at > :now
        AND a.starts_at >= :lower AND a.ends_at <= :upper
        AND p.status = 'PUBLISHED' AND s.status = 'ACTIVE'
        AND p.latitude IS NOT NULL AND p.longitude IS NOT NULL
      """, new MapSqlParameterSource("slots", slotIds).addValue("lower", lower).addValue("upper", upper)
      .addValue("now", now), (row, index) -> new BookableSlot(row.getObject(1, UUID.class),
      row.getObject(2, UUID.class), row.getObject(3, UUID.class), row.getObject(4, OffsetDateTime.class),
      row.getDouble(5), row.getDouble(6)));
 }

 /** A vetület írása sorosított: a frissítések és az újraépítés nem fésülődnek össze. */
 private void lock() {
  jdbc.getJdbcTemplate().execute("SELECT pg_advisory_xact_lock(740802031)");
 }
}
