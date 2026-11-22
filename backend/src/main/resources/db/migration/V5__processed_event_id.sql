ALTER TABLE processed_event ADD COLUMN id uuid;

UPDATE processed_event
SET id = gen_random_uuid()
WHERE id IS NULL;

ALTER TABLE processed_event ALTER COLUMN id SET NOT NULL;

ALTER TABLE processed_event DROP CONSTRAINT processed_event_pkey;

ALTER TABLE processed_event
    ADD CONSTRAINT processed_event_pkey PRIMARY KEY (id);

ALTER TABLE processed_event
    ADD CONSTRAINT uk_processed_event_consumer_event
    UNIQUE (consumer_name, event_id);
