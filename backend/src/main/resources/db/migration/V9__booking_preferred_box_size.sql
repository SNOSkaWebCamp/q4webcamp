ALTER TABLE bookings
    ADD COLUMN preferred_box_size VARCHAR(1);

ALTER TABLE bookings
    ADD CONSTRAINT chk_bookings_preferred_box_size
        CHECK (preferred_box_size IS NULL OR preferred_box_size IN ('S', 'M', 'L'));
