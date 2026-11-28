CREATE UNIQUE INDEX IF NOT EXISTS lower_boxes_name_idx ON boxes (LOWER(name));

ALTER TABLE boxes ADD CONSTRAINT chk_boxes_type CHECK (box_type IN ('CAT', 'DOG'));
