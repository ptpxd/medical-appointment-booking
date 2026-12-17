-- Törli a seed-dev-providers.sql által létrehozott tesztrendelőket és minden hozzájuk tartozó adatot
-- (szolgáltatás, időpont, foglalás, értesítés, vélemény). Csak a @seed.example.test címmel jelölt fiókokat érinti.
-- Futtatás: scripts\seed-dev-providers.ps1 -Remove

CREATE TEMP TABLE seed_users ON COMMIT DROP AS
SELECT id FROM app_user WHERE email LIKE '%@seed.example.test';

CREATE TEMP TABLE seed_providers ON COMMIT DROP AS
SELECT id FROM provider_profile WHERE owner_user_id IN (SELECT id FROM seed_users);

DELETE FROM notification WHERE booking_id IN (SELECT id FROM booking WHERE provider_profile_id IN (SELECT id FROM seed_providers));
DELETE FROM booking WHERE provider_profile_id IN (SELECT id FROM seed_providers);
DELETE FROM recommendation_slot WHERE provider_profile_id IN (SELECT id FROM seed_providers);
DELETE FROM availability_slot WHERE provider_profile_id IN (SELECT id FROM seed_providers);
DELETE FROM review WHERE provider_profile_id IN (SELECT id FROM seed_providers);
DELETE FROM provider_photo WHERE provider_profile_id IN (SELECT id FROM seed_providers);
DELETE FROM service_offering WHERE provider_profile_id IN (SELECT id FROM seed_providers);
DELETE FROM provider_profile WHERE id IN (SELECT id FROM seed_providers);
DELETE FROM provider_approval WHERE user_id IN (SELECT id FROM seed_users);
DELETE FROM app_user WHERE id IN (SELECT id FROM seed_users);
