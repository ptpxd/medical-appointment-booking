CREATE TABLE notification (
 id uuid PRIMARY KEY,
 event_id uuid NOT NULL,
 booking_id uuid NOT NULL REFERENCES booking(id),
 recipient_user_id uuid NOT NULL REFERENCES app_user(id),
 event_type varchar(100) NOT NULL,
 status varchar(20) NOT NULL CHECK (status IN ('PENDING', 'SENT')),
 attempt_count integer NOT NULL DEFAULT 0,
 next_attempt_at timestamptz NOT NULL DEFAULT now(),
 last_error varchar(200),
 accepted_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE (event_id, recipient_user_id)
);
CREATE INDEX notification_due_idx ON notification(next_attempt_at) WHERE status = 'PENDING';
