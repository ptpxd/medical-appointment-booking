-- Előre megadott ellátáskategóriák. A szolgáltató új szolgáltatásnál csak ezek közül választ;
-- a korábban automatikusan létrehozott kategóriák megmaradnak a meglévő szolgáltatásokon.
ALTER TABLE service_category ADD COLUMN predefined boolean NOT NULL DEFAULT false;

CREATE UNIQUE INDEX service_category_predefined_name ON service_category (lower(name)) WHERE predefined;

INSERT INTO service_category (id, name, predefined)
SELECT gen_random_uuid(), name, true FROM (VALUES
 ('Háziorvosi rendelés'),
 ('Gyermekorvosi rendelés'),
 ('Fogászat'),
 ('Szájsebészet'),
 ('Bőrgyógyászat'),
 ('Nőgyógyászat'),
 ('Szemészet'),
 ('Fül-orr-gégészet'),
 ('Kardiológia'),
 ('Belgyógyászat'),
 ('Ortopédia'),
 ('Neurológia'),
 ('Pszichiátria'),
 ('Pszichológia'),
 ('Urológia'),
 ('Gasztroenterológia'),
 ('Endokrinológia'),
 ('Fizioterápia'),
 ('Laborvizsgálat'),
 ('Ultrahang és képalkotás'),
 ('Dietetika')
) AS seed(name);
