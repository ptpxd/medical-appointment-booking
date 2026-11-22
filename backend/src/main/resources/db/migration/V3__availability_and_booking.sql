CREATE EXTENSION IF NOT EXISTS btree_gist;
CREATE TABLE availability_slot (
 id uuid PRIMARY KEY,
 provider_profile_id uuid NOT NULL REFERENCES provider_profile(id),
 service_id uuid NOT NULL REFERENCES service_offering(id),
 starts_at timestamptz NOT NULL,
 ends_at timestamptz NOT NULL,
 status varchar(20) NOT NULL CHECK(status IN ('OPEN','BOOKED','CLOSED')),
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(),
 CHECK(starts_at < ends_at)
);
CREATE INDEX availability_lookup_idx ON availability_slot(provider_profile_id, service_id, status, starts_at);
ALTER TABLE availability_slot ADD CONSTRAINT availability_no_overlap EXCLUDE USING gist (
 provider_profile_id WITH =,
 tstzrange(starts_at, ends_at, '[)') WITH &&
) WHERE (status = 'OPEN');
CREATE TABLE booking (
 id uuid PRIMARY KEY,
 patient_user_id uuid NOT NULL REFERENCES app_user(id),
 provider_profile_id uuid NOT NULL REFERENCES provider_profile(id),
 service_id uuid NOT NULL REFERENCES service_offering(id),
 availability_slot_id uuid NOT NULL UNIQUE REFERENCES availability_slot(id),
 starts_at timestamptz NOT NULL,
 ends_at timestamptz NOT NULL,
 status varchar(20) NOT NULL CHECK(status IN ('CONFIRMED','CANCELLED','COMPLETED','REJECTED')),
 idempotency_key uuid NOT NULL,
 payload_hash varchar(64) NOT NULL,
 cancelled_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(patient_user_id, idempotency_key),
 CHECK(starts_at < ends_at)
);
ALTER TABLE booking ADD CONSTRAINT booking_no_overlap EXCLUDE USING gist (
 provider_profile_id WITH =,
 tstzrange(starts_at, ends_at, '[)') WITH &&
) WHERE (status = 'CONFIRMED');
