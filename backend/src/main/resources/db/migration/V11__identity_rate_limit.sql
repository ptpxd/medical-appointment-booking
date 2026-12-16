CREATE TABLE identity_rate_limit_secret (
 id boolean PRIMARY KEY DEFAULT true CHECK (id),
 secret uuid NOT NULL DEFAULT gen_random_uuid()
);
INSERT INTO identity_rate_limit_secret (id) VALUES (true);

CREATE TABLE identity_rate_limit (
 bucket_key varchar(64) PRIMARY KEY,
 window_started_at timestamptz NOT NULL,
 request_count integer NOT NULL CHECK (request_count > 0)
);
CREATE INDEX identity_rate_limit_expiry_idx ON identity_rate_limit(window_started_at);
