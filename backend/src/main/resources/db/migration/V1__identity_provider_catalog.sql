CREATE TABLE app_user (
 id uuid PRIMARY KEY,
 email varchar(320) NOT NULL UNIQUE,
 password_hash varchar(255) NOT NULL,
 role varchar(20) NOT NULL CHECK(role IN ('PATIENT','PROVIDER')),
 status varchar(20) NOT NULL CHECK(status IN ('ACTIVE','DISABLED')),
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE provider_profile (
 id uuid PRIMARY KEY,
 owner_user_id uuid NOT NULL REFERENCES app_user(id),
 display_name varchar(160),
 description varchar(4000),
 public_contact varchar(240),
 address varchar(500),
 latitude double precision,
 longitude double precision,
 time_zone varchar(100) NOT NULL DEFAULT 'Europe/Budapest',
 status varchar(20) NOT NULL CHECK(status IN ('DRAFT','PUBLISHED','SUSPENDED')),
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(),
 CHECK(latitude IS NULL OR (latitude >= -90 AND latitude <= 90)),
 CHECK(longitude IS NULL OR (longitude >= -180 AND longitude <= 180))
);
CREATE TABLE service_offering (
 id uuid PRIMARY KEY,
 provider_profile_id uuid NOT NULL REFERENCES provider_profile(id),
 name varchar(160) NOT NULL,
 description varchar(4000),
 duration_minutes integer NOT NULL CHECK(duration_minutes BETWEEN 1 AND 480),
 status varchar(20) NOT NULL CHECK(status IN ('ACTIVE','INACTIVE')),
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now()
);
