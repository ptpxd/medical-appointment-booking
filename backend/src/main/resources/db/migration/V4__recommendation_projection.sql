CREATE TABLE recommendation_projection (
 provider_profile_id uuid PRIMARY KEY,
 display_name varchar(160),
 address varchar(500),
 latitude double precision,
 longitude double precision,
 time_zone varchar(100),
 refreshed_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE recommendation_slot (
 id uuid PRIMARY KEY,
 provider_profile_id uuid NOT NULL REFERENCES provider_profile(id),
 service_id uuid NOT NULL REFERENCES service_offering(id),
 starts_at timestamptz NOT NULL,
 ends_at timestamptz NOT NULL
);

