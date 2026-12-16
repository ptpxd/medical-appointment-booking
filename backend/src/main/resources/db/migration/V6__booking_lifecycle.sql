DO $$
BEGIN
 IF EXISTS (
  SELECT 1
  FROM availability_slot first_slot
  JOIN availability_slot second_slot
   ON first_slot.provider_profile_id = second_slot.provider_profile_id
   AND first_slot.id < second_slot.id
   AND tstzrange(first_slot.starts_at, first_slot.ends_at, '[)')
       && tstzrange(second_slot.starts_at, second_slot.ends_at, '[)')
  WHERE first_slot.status IN ('OPEN', 'BOOKED')
   AND second_slot.status IN ('OPEN', 'BOOKED')
 ) THEN
  RAISE EXCEPTION 'Cannot migrate: overlapping open or booked availability slots exist';
 END IF;
END $$;

ALTER TABLE booking DROP CONSTRAINT booking_availability_slot_id_key;
CREATE UNIQUE INDEX booking_active_slot_unique
 ON booking (availability_slot_id) WHERE status = 'CONFIRMED';

ALTER TABLE availability_slot DROP CONSTRAINT availability_no_overlap;
ALTER TABLE availability_slot ADD CONSTRAINT availability_no_overlap EXCLUDE USING gist (
 provider_profile_id WITH =,
 tstzrange(starts_at, ends_at, '[)') WITH &&
) WHERE (status IN ('OPEN', 'BOOKED'));
