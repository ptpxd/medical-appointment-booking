-- Az ajánlás olvasómodellje (spec 012) származtatott adat: a forrás (profil, szolgáltatás) törlésekor vele együtt
-- törlődik, és bármikor újraépíthető. Index a jelöltválasztáshoz (szolgáltatás + kezdés).
DELETE FROM recommendation_slot s
 WHERE NOT EXISTS (SELECT 1 FROM provider_profile p WHERE p.id = s.provider_profile_id)
    OR NOT EXISTS (SELECT 1 FROM service_offering o WHERE o.id = s.service_id);
DELETE FROM recommendation_projection r
 WHERE NOT EXISTS (SELECT 1 FROM provider_profile p WHERE p.id = r.provider_profile_id);

ALTER TABLE recommendation_slot DROP CONSTRAINT recommendation_slot_provider_profile_id_fkey;
ALTER TABLE recommendation_slot DROP CONSTRAINT recommendation_slot_service_id_fkey;
ALTER TABLE recommendation_slot
  ADD CONSTRAINT recommendation_slot_provider_profile_id_fkey
    FOREIGN KEY (provider_profile_id) REFERENCES provider_profile(id) ON DELETE CASCADE,
  ADD CONSTRAINT recommendation_slot_service_id_fkey
    FOREIGN KEY (service_id) REFERENCES service_offering(id) ON DELETE CASCADE;
ALTER TABLE recommendation_projection
  ADD CONSTRAINT recommendation_projection_provider_profile_id_fkey
    FOREIGN KEY (provider_profile_id) REFERENCES provider_profile(id) ON DELETE CASCADE;

CREATE INDEX recommendation_slot_service_starts_idx ON recommendation_slot (service_id, starts_at);
