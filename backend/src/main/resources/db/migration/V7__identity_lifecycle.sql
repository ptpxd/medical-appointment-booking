DO $$
BEGIN
 IF EXISTS (SELECT 1 FROM app_user GROUP BY lower(btrim(email)) HAVING count(*) > 1) THEN
  RAISE EXCEPTION 'Cannot normalize email addresses: duplicate accounts require manual review';
 END IF;
 IF EXISTS (SELECT 1 FROM app_user WHERE btrim(email) = '') THEN
  RAISE EXCEPTION 'Cannot normalize email addresses: blank account email requires manual review';
 END IF;
END $$;

UPDATE app_user SET email = lower(btrim(email));
ALTER TABLE app_user ADD CONSTRAINT app_user_email_normalized CHECK (email = lower(btrim(email)) AND email <> '');
ALTER TABLE app_user DROP CONSTRAINT app_user_role_check;
ALTER TABLE app_user ADD CONSTRAINT app_user_role_check CHECK (role IN ('PATIENT', 'PROVIDER', 'OPERATOR'));

CREATE TABLE password_reset_token (
 id uuid PRIMARY KEY,
 user_id uuid NOT NULL REFERENCES app_user(id),
 token_hash varchar(64) NOT NULL UNIQUE,
 expires_at timestamptz NOT NULL,
 used_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE provider_approval (
 id uuid PRIMARY KEY,
 user_id uuid NOT NULL REFERENCES app_user(id),
 status varchar(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
 requested_at timestamptz NOT NULL DEFAULT now(),
 decided_at timestamptz,
 decided_by uuid REFERENCES app_user(id),
 CHECK ((status = 'PENDING' AND decided_at IS NULL AND decided_by IS NULL)
     OR (status IN ('APPROVED', 'REJECTED') AND decided_at IS NOT NULL AND decided_by IS NOT NULL))
);
CREATE UNIQUE INDEX provider_approval_one_pending ON provider_approval(user_id) WHERE status = 'PENDING';
