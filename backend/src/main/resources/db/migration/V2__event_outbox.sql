CREATE TABLE outbox_event (
 event_id uuid PRIMARY KEY,
 aggregate_type varchar(100) NOT NULL,
 aggregate_id varchar(100) NOT NULL,
 event_type varchar(100) NOT NULL,
 payload jsonb NOT NULL,
 occurred_at timestamptz NOT NULL,
 published_at timestamptz,
 attempt_count integer NOT NULL DEFAULT 0,
 next_attempt_at timestamptz NOT NULL DEFAULT now(),
 last_error varchar(2000)
);
CREATE INDEX outbox_pending_idx ON outbox_event(next_attempt_at) WHERE published_at IS NULL;
CREATE TABLE processed_event (
 consumer_name varchar(100) NOT NULL,
 event_id uuid NOT NULL,
 processed_at timestamptz NOT NULL DEFAULT now(),
 PRIMARY KEY (consumer_name, event_id)
);
