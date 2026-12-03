-- Earlier castings have no recorded times. Keep that fact until a manager sets them.
ALTER TABLE castings
    ADD COLUMN IF NOT EXISTS start_time time,
    ADD COLUMN IF NOT EXISTS end_time time;
ALTER TABLE castings ADD CONSTRAINT casting_time_range CHECK (
    (start_time IS NULL AND end_time IS NULL) OR
    (start_time IS NOT NULL AND end_time IS NOT NULL AND start_time < end_time)
);

-- Identifiers and display names are snapshots; deleting an application retains its decisions.
CREATE TABLE entry_history (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entry_id bigint NOT NULL,
    casting_id bigint NOT NULL,
    model_name varchar(100) NOT NULL,
    previous_status varchar(20),
    new_status varchar(20),
    manager varchar(100) NOT NULL,
    changed_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CHECK (previous_status IS DISTINCT FROM new_status)
);
CREATE INDEX entry_history_casting_idx ON entry_history(casting_id, id DESC);
