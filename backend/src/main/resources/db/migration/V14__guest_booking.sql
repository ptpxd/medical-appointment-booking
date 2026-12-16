-- Vendégfoglalás: név + e-mail, e-mailes megerősítés. A függő foglalás ugyanúgy foglalja a slotot,
-- mint a megerősített, ezért az egyediségi és átfedési korlátok mindkét állapotra vonatkoznak.
ALTER TABLE booking ALTER COLUMN patient_user_id DROP NOT NULL;
ALTER TABLE booking ADD COLUMN guest_name varchar(120);
ALTER TABLE booking ADD COLUMN guest_email varchar(254);
ALTER TABLE booking ADD COLUMN privacy_accepted_at timestamptz;
ALTER TABLE booking ADD COLUMN confirmation_expires_at timestamptz;
ALTER TABLE booking ADD COLUMN confirmed_at timestamptz;

ALTER TABLE booking ADD CONSTRAINT booking_patient_or_guest
 CHECK ((patient_user_id IS NOT NULL) <> (guest_email IS NOT NULL));
ALTER TABLE booking ADD CONSTRAINT booking_guest_details
 CHECK (guest_email IS NULL OR (guest_name IS NOT NULL AND privacy_accepted_at IS NOT NULL
   AND guest_email = lower(btrim(guest_email))));

ALTER TABLE booking DROP CONSTRAINT booking_status_check;
ALTER TABLE booking ADD CONSTRAINT booking_status_check
 CHECK (status IN ('PENDING_CONFIRMATION','CONFIRMED','CANCELLED','COMPLETED','REJECTED','EXPIRED'));
ALTER TABLE booking ADD CONSTRAINT booking_pending_has_deadline
 CHECK (status <> 'PENDING_CONFIRMATION' OR confirmation_expires_at IS NOT NULL);

DROP INDEX booking_active_slot_unique;
CREATE UNIQUE INDEX booking_active_slot_unique
 ON booking (availability_slot_id) WHERE status IN ('CONFIRMED', 'PENDING_CONFIRMATION');

ALTER TABLE booking DROP CONSTRAINT booking_no_overlap;
ALTER TABLE booking ADD CONSTRAINT booking_no_overlap EXCLUDE USING gist (
 provider_profile_id WITH =,
 tstzrange(starts_at, ends_at, '[)') WITH &&
) WHERE (status IN ('CONFIRMED', 'PENDING_CONFIRMATION'));

CREATE UNIQUE INDEX booking_guest_idempotency ON booking (guest_email, idempotency_key) WHERE guest_email IS NOT NULL;
CREATE INDEX booking_guest_email_idx ON booking (guest_email) WHERE guest_email IS NOT NULL;
CREATE INDEX booking_pending_expiry_idx ON booking (confirmation_expires_at) WHERE status = 'PENDING_CONFIRMATION';

-- Értesítés fiók nélküli címzettnek.
ALTER TABLE notification ALTER COLUMN recipient_user_id DROP NOT NULL;
ALTER TABLE notification ADD COLUMN recipient_email varchar(254);
ALTER TABLE notification ADD CONSTRAINT notification_recipient
 CHECK ((recipient_user_id IS NULL) <> (recipient_email IS NULL));
CREATE UNIQUE INDEX notification_event_email ON notification (event_id, recipient_email) WHERE recipient_email IS NOT NULL;

-- Általános kimenő levélsor. A szöveg és a hivatkozás küldéskor készül, így itt nincs érvényes hivatkozás.
CREATE TABLE email_outbox (
 id uuid PRIMARY KEY,
 kind varchar(40) NOT NULL,
 reference_id uuid,
 recipient_email varchar(254) NOT NULL,
 status varchar(20) NOT NULL CHECK (status IN ('PENDING', 'SENT', 'DISCARDED')),
 attempt_count integer NOT NULL DEFAULT 0,
 next_attempt_at timestamptz NOT NULL DEFAULT now(),
 last_error varchar(200),
 accepted_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX email_outbox_due_idx ON email_outbox (next_attempt_at) WHERE status = 'PENDING';
