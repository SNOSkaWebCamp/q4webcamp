ALTER TABLE pets
    ADD COLUMN feeding_times JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN care_instructions TEXT;

ALTER TABLE daily_tasks
    ADD COLUMN task_type VARCHAR(30) NOT NULL DEFAULT 'CUSTOM',
    ADD COLUMN scheduled_time TIME,
    ADD COLUMN is_auto_generated BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN created_by_user_id INT REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN completed_by_user_id INT REFERENCES users(id) ON DELETE SET NULL;

ALTER TABLE daily_tasks
    ADD CONSTRAINT chk_daily_tasks_type CHECK (
        task_type IN ('FEEDING', 'DIET', 'WALKING', 'HEALTH_CHECK', 'MEDICATION', 'CUSTOM')
    );

CREATE INDEX daily_tasks_completed_by_idx ON daily_tasks(completed_by_user_id);
