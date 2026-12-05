CREATE TABLE users (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    matric_no       VARCHAR(20)  NOT NULL UNIQUE,
    email           VARCHAR(120) NOT NULL UNIQUE,
    full_name       VARCHAR(100) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(30)  NOT NULL DEFAULT 'STUDENT',
    club_id         BIGINT,
    credit_score    INT          NOT NULL DEFAULT 100,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE resources (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    club_id         BIGINT,
    resource_type   VARCHAR(30)  NOT NULL,
    title           VARCHAR(150) NOT NULL,
    location        VARCHAR(150) NOT NULL,
    max_per_user    INT          NOT NULL DEFAULT 1,
    min_credit      INT          NOT NULL DEFAULT 60,
    attributes      JSONB        NOT NULL DEFAULT '{}'::jsonb,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_resources_type_status ON resources (resource_type, status);
CREATE INDEX idx_resources_attributes_gin ON resources USING GIN (attributes);

CREATE TABLE slot_inventories (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    resource_id     BIGINT       NOT NULL REFERENCES resources(id) ON DELETE CASCADE,
    slot_date       DATE         NOT NULL,
    start_time      TIME         NOT NULL,
    end_time        TIME         NOT NULL,
    total_quota     INT          NOT NULL CHECK (total_quota > 0),
    available_quota INT          NOT NULL CHECK (available_quota >= 0),
    version         INT          NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (resource_id, slot_date, start_time)
);

CREATE INDEX idx_slot_resource_date ON slot_inventories (resource_id, slot_date);

CREATE TABLE bookings (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_no      VARCHAR(32)  NOT NULL UNIQUE,
    user_id         BIGINT       NOT NULL REFERENCES users(id),
    resource_id     BIGINT       NOT NULL REFERENCES resources(id),
    slot_id         BIGINT       NOT NULL REFERENCES slot_inventories(id),
    idempotency_key VARCHAR(64)  NOT NULL UNIQUE,
    status          VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED',
    qr_token        VARCHAR(64)  NOT NULL UNIQUE,
    checked_in_at   TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_bookings_user_status ON bookings (user_id, status);
CREATE INDEX idx_bookings_slot_status ON bookings (slot_id, status);

CREATE TABLE waitlist_entries (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES users(id),
    slot_id         BIGINT       NOT NULL REFERENCES slot_inventories(id),
    status          VARCHAR(20)  NOT NULL DEFAULT 'WAITING',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, slot_id)
);

CREATE INDEX idx_waitlist_slot_waiting ON waitlist_entries (slot_id, status, created_at);

CREATE TABLE credit_logs (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES users(id),
    booking_id      BIGINT       REFERENCES bookings(id),
    delta           INT          NOT NULL,
    balance_after   INT          NOT NULL,
    reason          VARCHAR(200) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_credit_logs_user ON credit_logs (user_id, created_at DESC);

CREATE TABLE outbox_events (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    aggregate_type  VARCHAR(50)  NOT NULL,
    aggregate_id    VARCHAR(64)  NOT NULL,
    event_type      VARCHAR(80)  NOT NULL,
    payload         JSONB        NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    retry_count     INT          NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    sent_at         TIMESTAMPTZ
);

CREATE INDEX idx_outbox_pending ON outbox_events (status, created_at) WHERE status = 'PENDING';
