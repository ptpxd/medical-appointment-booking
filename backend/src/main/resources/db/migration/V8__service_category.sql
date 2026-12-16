CREATE TABLE service_category (
 id uuid PRIMARY KEY,
 name varchar(160) NOT NULL
);

ALTER TABLE service_offering ADD COLUMN category_id uuid REFERENCES service_category(id);

CREATE TEMPORARY TABLE category_migration (
 offering_id uuid PRIMARY KEY,
 category_id uuid NOT NULL,
 name varchar(160) NOT NULL
) ON COMMIT DROP;

INSERT INTO category_migration (offering_id, category_id, name)
SELECT id, gen_random_uuid(), name FROM service_offering;

INSERT INTO service_category (id, name)
SELECT category_id, name FROM category_migration;

UPDATE service_offering AS offering SET category_id = migration.category_id
FROM category_migration AS migration WHERE offering.id = migration.offering_id;

ALTER TABLE service_offering ALTER COLUMN category_id SET NOT NULL;
CREATE INDEX service_offering_category_status ON service_offering(category_id, status);
