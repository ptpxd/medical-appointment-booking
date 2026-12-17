-- Tesztrendelők a helyi (dev) adatbázisba (fiktív nevek és utcák, a „(fiktív)” jelölés szándékos): 16 közzétett rendelő 10 településen, különböző ellátáskategóriákkal,
-- a következő 14 nap hétköznapjaira szabad időpontokkal és néhány közzétett véleménnyel.
-- Újrafuttatható: előbb törli a korábbi tesztrendelőket (remove-dev-providers.sql), utána újra létrehozza őket.
-- A fiókok jelölése: rendelo-<n>@seed.example.test (belépni velük nem lehet).
-- Futtatás: scripts\seed-dev-providers.ps1

SET client_encoding = 'UTF8';

\ir remove-dev-providers.sql

CREATE TEMP TABLE seed_def (n int, name text, postal text, city text, street text, description text, contact text)
  ON COMMIT DROP;
INSERT INTO seed_def VALUES
 (1, 'Dr. Teszt Elek – Próba Háziorvosi Rendelő (fiktív)', '1052', 'Budapest', 'Kitalált utca 1.',
     'Felnőtt háziorvosi ellátás, receptírás, beutalók. Akadálymentes rendelő a belvárosban.', '+36 1 555 0101'),
 (2, 'Mintamosoly Fogászat (fiktív)', '1114', 'Budapest', 'Képzelet utca 2.',
     'Esztétikai és általános fogászat, fogkőeltávolítás, tömés, foghúzás.', '+36 1 555 0102'),
 (3, 'Dr. Gipsz Jakab bőrgyógyász (fiktív)', '1137', 'Budapest', 'Próba körút 3.',
     'Anyajegyszűrés digitális dermatoszkóppal, bőrgyógyászati konzultáció.', '+36 1 555 0103'),
 (4, 'Példaváros Gyermekorvosi Rendelő (fiktív)', '1191', 'Budapest', 'Teszt utca 4.',
     'Gyermekorvosi vizsgálatok és védőoltások csecsemőkortól 18 éves korig.', '+36 1 555 0104'),
 (5, 'Dr. Minta Mária szemész (fiktív)', '4032', 'Debrecen', 'Kitalált tér 5.',
     'Teljes körű szemvizsgálat, szemüveg- és kontaktlencse-felírás.', '+36 52 555 0105'),
 (6, 'Dr. Kamu Kamilla kardiológus (fiktív)', '4024', 'Debrecen', 'Álomkert utca 6.',
     'Kardiológiai kivizsgálás, EKG, terheléses vizsgálat előjegyzéssel.', '+36 52 555 0106'),
 (7, 'Dr. Próba Pál ortopéd (fiktív)', '6720', 'Szeged', 'Mesesor utca 7.',
     'Ortopédiai vizsgálat, sportsérülések kezelése, gyógytorna-javaslat.', '+36 62 555 0107'),
 (8, 'Dr. Fikció Ferenc fül-orr-gégész (fiktív)', '7621', 'Pécs', 'Kitalált köz 8.',
     'Fül-orr-gégészeti vizsgálat és hallásvizsgálat felnőtteknek és gyerekeknek.', '+36 72 555 0108'),
 (9, 'Dr. Ál Adél nőgyógyász (fiktív)', '9021', 'Győr', 'Teszt sétány 9.',
     'Nőgyógyászati vizsgálat, méhnyakszűrés, ultrahang.', '+36 96 555 0109'),
 (10, 'Dr. Placebo Piroska belgyógyász (fiktív)', '3525', 'Miskolc', 'Próba utca 10.',
     'Belgyógyászati kivizsgálás és hasi ultrahang.', '+36 46 555 0110'),
 (11, 'Mintamozgás Fizioterápia (fiktív)', '4400', 'Nyíregyháza', 'Képzelet tér 11.',
     'Gyógytorna, masszázs, rehabilitáció műtét vagy sérülés után.', '+36 42 555 0111'),
 (12, 'Próbacső Labor (fiktív)', '6000', 'Kecskemét', 'Teszt tér 12.',
     'Vérvétel és laborcsomagok, eredmény akár másnapra.', '+36 76 555 0112'),
 (13, 'Dr. Hamis Henrik neurológus (fiktív)', '8000', 'Székesfehérvár', 'Kitalált út 13.',
     'Neurológiai vizsgálat fejfájás, szédülés, zsibbadás esetén.', '+36 22 555 0113'),
 (14, 'Dr. Lélek Lenke pszichológus (fiktív)', '3300', 'Eger', 'Álomkert tér 14.',
     'Egyéni pszichológiai konzultáció felnőtteknek.', '+36 36 555 0114'),
 (15, 'Dr. Fogas Fanni fogorvos (fiktív)', '2000', 'Szentendre', 'Mesesor tér 15.',
     'Fogkőeltávolítás, fogfehérítés, családi fogászat.', '+36 26 555 0115'),
 (16, 'Dr. Nemlétező Nándor háziorvos (fiktív)', '2600', 'Vác', 'Teszt köz 16.',
     'Háziorvosi rendelés felnőtteknek.', NULL);

CREATE TEMP TABLE seed_service_def (n int, name text, category text, minutes int) ON COMMIT DROP;
INSERT INTO seed_service_def VALUES
 (1, 'Háziorvosi vizsgálat', 'Háziorvosi rendelés', 20), (1, 'Receptírás', 'Háziorvosi rendelés', 10),
 (1, 'Vérvétel', 'Laborvizsgálat', 10),
 (2, 'Fogkőeltávolítás', 'Fogászat', 30), (2, 'Tömés', 'Fogászat', 45), (2, 'Foghúzás', 'Szájsebészet', 30),
 (3, 'Anyajegyszűrés', 'Bőrgyógyászat', 30), (3, 'Bőrgyógyászati konzultáció', 'Bőrgyógyászat', 20),
 (4, 'Gyermekorvosi vizsgálat', 'Gyermekorvosi rendelés', 20), (4, 'Védőoltás', 'Gyermekorvosi rendelés', 15),
 (5, 'Szemvizsgálat', 'Szemészet', 30), (5, 'Szemüveg-felírás', 'Szemészet', 20),
 (6, 'Kardiológiai vizsgálat', 'Kardiológia', 40), (6, 'EKG', 'Kardiológia', 20),
 (7, 'Ortopédiai vizsgálat', 'Ortopédia', 30), (7, 'Sportsérülés-konzultáció', 'Ortopédia', 30),
 (8, 'Fül-orr-gégészeti vizsgálat', 'Fül-orr-gégészet', 30), (8, 'Hallásvizsgálat', 'Fül-orr-gégészet', 30),
 (9, 'Nőgyógyászati vizsgálat', 'Nőgyógyászat', 30), (9, 'Méhnyakszűrés', 'Nőgyógyászat', 20),
 (10, 'Belgyógyászati vizsgálat', 'Belgyógyászat', 40), (10, 'Hasi ultrahang', 'Gasztroenterológia', 30),
 (11, 'Gyógytorna', 'Fizioterápia', 45), (11, 'Masszázs', 'Fizioterápia', 30),
 (12, 'Vérvétel', 'Laborvizsgálat', 10), (12, 'Teljes laborcsomag', 'Laborvizsgálat', 15),
 (13, 'Neurológiai vizsgálat', 'Neurológia', 45),
 (14, 'Pszichológiai konzultáció', 'Pszichológia', 50),
 (15, 'Fogkőeltávolítás', 'Fogászat', 30), (15, 'Fogfehérítés', 'Fogászat', 60),
 (16, 'Háziorvosi vizsgálat', 'Háziorvosi rendelés', 20);

-- Elírás esetén álljon meg, ne hagyjon ki csendben rendelőt vagy szolgáltatást.
DO $$
BEGIN
 IF EXISTS (SELECT 1 FROM seed_def d LEFT JOIN settlement s ON s.postal_code = d.postal AND s.name = d.city
            WHERE s.id IS NULL) THEN
  RAISE EXCEPTION 'Ismeretlen település a tesztrendelők listájában';
 END IF;
 IF EXISTS (SELECT 1 FROM seed_service_def d LEFT JOIN service_category c ON c.name = d.category
            WHERE c.id IS NULL) THEN
  RAISE EXCEPTION 'Ismeretlen ellátáskategória a tesztszolgáltatások listájában';
 END IF;
END $$;

CREATE TEMP TABLE seed_ids ON COMMIT DROP AS
SELECT n, gen_random_uuid() AS user_id, gen_random_uuid() AS provider_id FROM seed_def;

INSERT INTO app_user (id, email, password_hash, role, status)
SELECT user_id, 'rendelo-' || n || '@seed.example.test', '!seed-no-login', 'PROVIDER', 'ACTIVE' FROM seed_ids;

-- A koordináta a település koordinátája kis eltolással, hogy a budapesti rendelők ne egy pontra essenek.
INSERT INTO provider_profile (id, owner_user_id, display_name, description, public_contact, address, latitude,
                              longitude, status, settlement_id, street_address)
SELECT i.provider_id, i.user_id, d.name, d.description, d.contact, s.postal_code || ' ' || s.name || ', ' || d.street,
       s.latitude + ((d.n % 5) - 2) * 0.006, s.longitude + ((d.n % 3) - 1) * 0.008, 'PUBLISHED', s.id, d.street
FROM seed_def d
JOIN seed_ids i USING (n)
JOIN settlement s ON s.postal_code = d.postal AND s.name = d.city;

CREATE TEMP TABLE seed_services ON COMMIT DROP AS
SELECT gen_random_uuid() AS id, i.provider_id, d.n, d.name, c.id AS category_id, d.minutes,
       (row_number() OVER (PARTITION BY d.n ORDER BY d.name) - 1)::int AS idx,
       (count(*) OVER (PARTITION BY d.n))::int AS cnt
FROM seed_service_def d
JOIN seed_ids i USING (n)
JOIN service_category c ON c.name = d.category;

INSERT INTO service_offering (id, provider_profile_id, name, duration_minutes, status, category_id)
SELECT id, provider_id, name, minutes, 'ACTIVE', category_id FROM seed_services;

-- Hétköznap 8 és 15 óra között óránként egy lehetséges időpont, kb. 60%-uk szabad; a szolgáltatások váltakoznak.
-- Minden szolgáltatás legfeljebb 60 perces, így egy rendelőn belül az időpontok nem fednek át.
INSERT INTO availability_slot (id, provider_profile_id, service_id, starts_at, ends_at, status)
SELECT gen_random_uuid(), sv.provider_id, sv.id, t.starts_at, t.starts_at + make_interval(mins => sv.minutes), 'OPEN'
FROM (
 SELECT i.n, (slot_day::date + make_time(slot_hour, 0, 0)) AT TIME ZONE 'Europe/Budapest' AS starts_at,
        extract(doy FROM slot_day)::int + slot_hour AS slot_no
 FROM seed_ids i
 CROSS JOIN generate_series((now() AT TIME ZONE 'Europe/Budapest')::date + 1,
                            (now() AT TIME ZONE 'Europe/Budapest')::date + 14, interval '1 day') AS slot_day
 CROSS JOIN generate_series(8, 15) AS slot_hour
 WHERE extract(isodow FROM slot_day) < 6 AND random() < 0.6
) t
JOIN seed_services sv ON sv.n = t.n AND sv.idx = t.slot_no % sv.cnt;

-- Közzétett vélemények: rendelőnként 0–3 darab, hogy az átlag és a darabszám is látsszon.
INSERT INTO review (id, provider_profile_id, email, nickname, rating, body, status, created_at, confirmed_at)
SELECT gen_random_uuid(), i.provider_id, 'velemeny-' || r.k || '-' || i.n || '@seed.example.test', r.nickname,
       greatest(1, r.rating - (i.n % 3 = 0)::int), r.body, 'PUBLISHED',
       now() - make_interval(days => r.k * 3), now() - make_interval(days => r.k * 3)
FROM seed_ids i
CROSS JOIN (VALUES (1, 'Kati', 5, 'Kedves, alapos és pontos volt.'),
                   (2, 'Józsi', 4, 'Rövid várakozás, érthető magyarázat.'),
                   (3, 'Anna', 5, 'Csak ajánlani tudom.')) AS r(k, nickname, rating, body)
WHERE r.k <= i.n % 4;

SELECT (SELECT count(*) FROM seed_ids) AS rendelok,
       (SELECT count(*) FROM seed_services) AS szolgaltatasok,
       (SELECT count(*) FROM availability_slot WHERE provider_profile_id IN (SELECT provider_id FROM seed_ids)) AS idopontok,
       (SELECT count(*) FROM review WHERE provider_profile_id IN (SELECT provider_id FROM seed_ids)) AS velemenyek;
