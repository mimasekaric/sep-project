-- user-db: users of the online parking system

CREATE TABLE app_user
(
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email                 VARCHAR(255) NOT NULL UNIQUE,
    password_hash         VARCHAR(255) NOT NULL,
    first_name            VARCHAR(100) NOT NULL,
    last_name             VARCHAR(100) NOT NULL,
    -- how many minutes before the parking expires the user is notified (spec: default 5 min)
    minutes_before_expiry INT          NOT NULL DEFAULT 5 CHECK (minutes_before_expiry > 0)
);
