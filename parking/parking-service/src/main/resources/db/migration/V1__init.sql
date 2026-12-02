-- parking-db: zones, tariffs, vehicles, parking orders and sessions

CREATE TABLE parking_zone
(
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name                 VARCHAR(100) NOT NULL UNIQUE,
    currency             VARCHAR(3)   NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    min_duration_minutes INT          NOT NULL CHECK (min_duration_minutes > 0),
    max_duration_minutes INT          NOT NULL,
    max_extensions       INT          NOT NULL DEFAULT 0 CHECK (max_extensions >= 0), -- 0 = extension not allowed
    CHECK (max_duration_minutes >= min_duration_minutes)
);

-- Price of a zone depending on day and time (also defines the charging hours)
CREATE TABLE tariff
(
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    zone_id        BIGINT        NOT NULL REFERENCES parking_zone (id),
    days           VARCHAR(50)   NOT NULL, -- e.g. MON-FRI, SAT
    time_from      TIME          NOT NULL,
    time_to        TIME          NOT NULL,
    price_per_hour NUMERIC(12, 2) NOT NULL CHECK (price_per_hour >= 0)
);
CREATE INDEX idx_tariff_zone ON tariff (zone_id);

CREATE TABLE vehicle
(
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id       BIGINT      NOT NULL, -- app_user.id in user-db (no FK across databases)
    license_plate VARCHAR(20) NOT NULL,
    CONSTRAINT uq_vehicle_user_plate UNIQUE (user_id, license_plate)
);

CREATE TABLE parking_session
(
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    vehicle_id        BIGINT      NOT NULL REFERENCES vehicle (id),
    zone_id           BIGINT      NOT NULL REFERENCES parking_zone (id),
    start_time        TIMESTAMPTZ NOT NULL,
    end_time          TIMESTAMPTZ NOT NULL,
    status            VARCHAR(30) NOT NULL,
    notification_sent BOOLEAN     NOT NULL DEFAULT FALSE,
    version           INT         NOT NULL DEFAULT 0 -- optimistic locking (concurrent extensions, spec case 6)
);
CREATE INDEX idx_session_vehicle ON parking_session (vehicle_id);
CREATE INDEX idx_session_status_end ON parking_session (status, end_time);

-- Every status / end time change of a session (spec case 7: keep the trail of all status changes)
CREATE TABLE session_history
(
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    session_id BIGINT      NOT NULL REFERENCES parking_session (id),
    status     VARCHAR(30) NOT NULL,
    end_time   TIMESTAMPTZ NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_session_history_session ON session_history (session_id);

-- A purchase: a new parking or an extension of an existing session
CREATE TABLE parking_order
(
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    merchant_order_id     UUID           NOT NULL UNIQUE, -- MERCHANT_ORDER_ID sent to the PSP
    vehicle_id            BIGINT         NOT NULL REFERENCES vehicle (id),
    zone_id               BIGINT         NOT NULL REFERENCES parking_zone (id),
    session_id            BIGINT REFERENCES parking_session (id), -- extension: existing session; new: set on activation
    type                  VARCHAR(20)    NOT NULL,                -- NEW, EXTENSION
    duration_minutes      INT            NOT NULL CHECK (duration_minutes > 0),
    amount                NUMERIC(12, 2) NOT NULL CHECK (amount > 0), -- locked price shown to the user (spec case 1)
    currency              VARCHAR(3)     NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    status                VARCHAR(30)    NOT NULL,
    global_transaction_id VARCHAR(100),
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_order_session ON parking_order (session_id);
