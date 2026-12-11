-- Capilo V0 initial schema (specs/001-capilo-booking-v0/data-model.md)

CREATE TABLE app_user (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(10)  NOT NULL CHECK (role IN ('ADMIN', 'MANAGER')),
    blocked       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE business (
    id           BIGSERIAL PRIMARY KEY,
    name         VARCHAR(120) NOT NULL CHECK (length(trim(name)) > 0),
    slug         VARCHAR(140) NOT NULL UNIQUE,
    hourly_quota INTEGER      NOT NULL DEFAULT 1 CHECK (hourly_quota > 0),
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE business_access (
    business_id BIGINT    NOT NULL REFERENCES business (id),
    user_id     BIGINT    NOT NULL REFERENCES app_user (id),
    granted_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (business_id, user_id)
);

CREATE TABLE service (
    id               BIGSERIAL PRIMARY KEY,
    business_id      BIGINT         NOT NULL REFERENCES business (id),
    name             VARCHAR(120)   NOT NULL CHECK (length(trim(name)) > 0),
    duration_minutes INTEGER        NOT NULL CHECK (duration_minutes > 0),
    price            NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    active           BOOLEAN        NOT NULL DEFAULT TRUE
);

CREATE TABLE opening_hours (
    id          BIGSERIAL PRIMARY KEY,
    business_id BIGINT   NOT NULL REFERENCES business (id),
    day_of_week SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    opens_at    TIME     NOT NULL,
    closes_at   TIME     NOT NULL,
    CHECK (closes_at > opens_at)
);

CREATE TABLE availability_block (
    id          BIGSERIAL PRIMARY KEY,
    business_id BIGINT       NOT NULL REFERENCES business (id),
    starts_at   TIMESTAMP    NOT NULL,
    ends_at     TIMESTAMP    NOT NULL,
    reason      VARCHAR(200),
    CHECK (ends_at > starts_at)
);

CREATE TABLE booking (
    id           BIGSERIAL PRIMARY KEY,
    business_id  BIGINT       NOT NULL REFERENCES business (id),
    service_id   BIGINT       NOT NULL REFERENCES service (id),
    client_name  VARCHAR(120) NOT NULL CHECK (length(trim(client_name)) > 0),
    client_phone VARCHAR(16)  NOT NULL,
    starts_at    TIMESTAMP    NOT NULL,
    ends_at      TIMESTAMP    NOT NULL,
    status       VARCHAR(10)  NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED')),
    origin       VARCHAR(10)  NOT NULL CHECK (origin IN ('REQUEST', 'MANUAL')),
    status_token VARCHAR(43)  UNIQUE,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at   TIMESTAMP,
    CHECK (ends_at > starts_at),
    CHECK (EXTRACT(MINUTE FROM starts_at)::int % 15 = 0 AND EXTRACT(SECOND FROM starts_at) = 0)
);

CREATE INDEX booking_business_status_start_idx ON booking (business_id, status, starts_at);

CREATE TABLE password_reset_token (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT    NOT NULL REFERENCES app_user (id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    used_at    TIMESTAMP
);
