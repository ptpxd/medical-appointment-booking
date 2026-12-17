-- A rendelő helye pontos-e: true, ha a szolgáltató a térképen megjelölte; false, ha a település középpontja (spec 011).
ALTER TABLE provider_profile ADD COLUMN location_precise boolean NOT NULL DEFAULT false;
