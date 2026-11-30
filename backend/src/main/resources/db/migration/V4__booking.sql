ALTER TABLE bookings
    DROP CONSTRAINT bookings_no_box_overlap;

ALTER TABLE bookings
    ALTER COLUMN box_id DROP NOT NULL;

ALTER TABLE bookings
    ADD CONSTRAINT check_booking_box_assignment CHECK (
        status IN ('PENDING', 'CANCELLED') OR box_id IS NOT NULL
    );

ALTER TABLE bookings
    ADD CONSTRAINT bookings_no_box_overlap EXCLUDE USING GIST (
        box_id WITH =,
        (daterange(check_in_date, check_out_date, '[)')) WITH &&
    ) WHERE (box_id IS NOT NULL AND status <> 'CANCELLED');
