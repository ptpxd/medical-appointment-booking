-- Vélemények: e-mailes megerősítés után közzétéve, csak becenévvel; szakemberenként e-mail címenként egy.
CREATE TABLE review (
 id uuid PRIMARY KEY,
 provider_profile_id uuid NOT NULL REFERENCES provider_profile(id),
 email varchar(254) NOT NULL CHECK (email = lower(btrim(email))),
 nickname varchar(40) NOT NULL CHECK (char_length(btrim(nickname)) BETWEEN 2 AND 40),
 rating smallint NOT NULL CHECK (rating BETWEEN 1 AND 5),
 body varchar(2000) NOT NULL CHECK (char_length(btrim(body)) >= 1),
 status varchar(20) NOT NULL CHECK (status IN ('PENDING_EMAIL', 'PUBLISHED', 'HIDDEN')),
 reported_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now(),
 confirmed_at timestamptz
);
CREATE UNIQUE INDEX review_one_per_email ON review (provider_profile_id, email) WHERE status <> 'PENDING_EMAIL';
CREATE INDEX review_public_idx ON review (provider_profile_id, status, confirmed_at DESC);
CREATE INDEX review_pending_email_idx ON review (email) WHERE status = 'PENDING_EMAIL';
