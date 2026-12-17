-- A szolgáltatói foglaláslista (spec 012) szolgáltatóra szűr, és kezdés szerint lapoz.
CREATE INDEX booking_provider_starts_idx ON booking (provider_profile_id, starts_at);
