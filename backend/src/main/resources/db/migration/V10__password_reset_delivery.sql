ALTER TABLE app_user ADD COLUMN auth_version bigint NOT NULL DEFAULT 0;

CREATE TABLE password_reset_delivery (
 token_id uuid PRIMARY KEY REFERENCES password_reset_token(id),
 status varchar(20) NOT NULL CHECK (status IN ('PENDING', 'SENT', 'EXPIRED')),
 attempt_count integer NOT NULL DEFAULT 0,
 next_attempt_at timestamptz NOT NULL DEFAULT now(),
 last_error varchar(200),
 accepted_at timestamptz
);
CREATE INDEX password_reset_delivery_due_idx ON password_reset_delivery(next_attempt_at) WHERE status = 'PENDING';
