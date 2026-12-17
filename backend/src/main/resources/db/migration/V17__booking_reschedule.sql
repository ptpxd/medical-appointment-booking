-- Időpont-módosítás: a foglalás ugyanaz a sor marad (a kezelő hivatkozás érvényes), az előző kezdési idő
-- a levélhez és a szolgáltatói listához megmarad.
ALTER TABLE booking ADD COLUMN previous_starts_at timestamptz;
ALTER TABLE booking ADD COLUMN rescheduled_at timestamptz;
ALTER TABLE booking ADD CONSTRAINT booking_reschedule_details
 CHECK ((previous_starts_at IS NULL) = (rescheduled_at IS NULL));
