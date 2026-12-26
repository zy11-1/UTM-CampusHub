-- 1. User-scoped idempotency constraint on bookings
ALTER TABLE bookings DROP CONSTRAINT IF EXISTS bookings_idempotency_key_key;
ALTER TABLE bookings ADD CONSTRAINT uk_booking_user_idempotency UNIQUE (user_id, idempotency_key);

-- 2. Business-level CHECK constraints
ALTER TABLE slot_inventories
    ADD CONSTRAINT chk_available_quota_lte_total CHECK (available_quota <= total_quota),
    ADD CONSTRAINT chk_slot_time_range CHECK (end_time > start_time);

ALTER TABLE resources
    ADD CONSTRAINT chk_resources_max_per_user CHECK (max_per_user > 0),
    ADD CONSTRAINT chk_resources_min_credit CHECK (min_credit BETWEEN 0 AND 100);

ALTER TABLE users
    ADD CONSTRAINT chk_users_credit_score CHECK (credit_score BETWEEN 0 AND 100);

ALTER TABLE bookings
    ADD CONSTRAINT chk_bookings_status CHECK (status IN ('CONFIRMED', 'CHECKED_IN', 'CANCELLED', 'NO_SHOW'));

-- 3. Clubs table & foreign keys (backfill any existing club_id values)
CREATE TABLE IF NOT EXISTS clubs (
    id          BIGINT PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description TEXT,
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO clubs (id, name, description, status)
SELECT DISTINCT c.club_id, 'Club ' || c.club_id, 'Backfilled club record', 'ACTIVE'
FROM (
    SELECT club_id FROM users WHERE club_id IS NOT NULL
    UNION
    SELECT club_id FROM resources WHERE club_id IS NOT NULL
) c
ON CONFLICT (id) DO NOTHING;

INSERT INTO clubs (id, name, description, status)
VALUES (101, 'UTM Sports & Club', 'Default seeded UTM sports and club organization', 'ACTIVE')
ON CONFLICT (id) DO NOTHING;

ALTER TABLE users
    ADD CONSTRAINT fk_users_club FOREIGN KEY (club_id) REFERENCES clubs(id);

ALTER TABLE resources
    ADD CONSTRAINT fk_resources_club FOREIGN KEY (club_id) REFERENCES clubs(id);

-- 4. Credit log event deduplication
ALTER TABLE credit_logs
    ADD COLUMN IF NOT EXISTS event_type VARCHAR(40);

CREATE UNIQUE INDEX IF NOT EXISTS uk_credit_booking_event
    ON credit_logs (booking_id, event_type)
    WHERE booking_id IS NOT NULL AND event_type IS NOT NULL;
