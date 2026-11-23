CREATE TABLE boxes (
    id SERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    size VARCHAR(20) NOT NULL,
    box_type VARCHAR(20) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_boxes_name UNIQUE (name),
    CONSTRAINT chk_boxes_size CHECK (size IN ('S', 'M', 'L'))
);

CREATE TABLE pets (
    id SERIAL PRIMARY KEY,
    owner_id INT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    name VARCHAR(50) NOT NULL,
    type VARCHAR(20) NOT NULL,
    breed VARCHAR(50),
    diet_restrictions TEXT,
    CONSTRAINT chk_pets_type CHECK (type IN ('CAT', 'DOG'))
);

CREATE INDEX idx_pets_owner_id ON pets(owner_id);

CREATE TABLE bookings (
    id SERIAL PRIMARY KEY,
    pet_id INT NOT NULL REFERENCES pets(id) ON DELETE RESTRICT,
    box_id INT NOT NULL REFERENCES boxes(id) ON DELETE RESTRICT,
    check_in_date DATE NOT NULL,
    check_out_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT check_booking_dates CHECK (check_out_date > check_in_date),
    CONSTRAINT chk_bookings_status CHECK (
        status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'CHECKED_OUT', 'CANCELLED')
    ),
     CONSTRAINT bookings_no_box_overlap EXCLUDE USING GIST (
        box_id WITH =,
        (daterange(check_in_date, check_out_date, '[)')) WITH &&
    ) WHERE (status <> 'CANCELLED')
);

CREATE INDEX idx_bookings_pet_id ON bookings(pet_id);
CREATE INDEX idx_bookings_box_id ON bookings(box_id);

CREATE TABLE daily_tasks (
    id SERIAL PRIMARY KEY,
    booking_id INT NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    task_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    comment TEXT,
    completed_at TIMESTAMPTZ,
    CONSTRAINT chk_daily_tasks_status CHECK (status IN ('PENDING', 'COMPLETED')),
    CONSTRAINT check_task_completion CHECK (
        (status = 'COMPLETED' AND completed_at IS NOT NULL) OR
        (status = 'PENDING' AND completed_at IS NULL)
    )
);

CREATE INDEX daily_tasks_date_idx ON daily_tasks(booking_id, task_date);