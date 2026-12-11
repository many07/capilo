-- Email verification with a 6-digit code at registration (spec 002).
-- Existing accounts and businesses stay verified (RF-10) through the defaults.

ALTER TABLE app_user ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE business ADD COLUMN pending_verification BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE email_verification_code (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    code            VARCHAR(6)  NOT NULL CHECK (code ~ '^[0-9]{6}$'),
    sent_at         TIMESTAMP   NOT NULL,
    expires_at      TIMESTAMP   NOT NULL,
    failed_attempts INTEGER     NOT NULL DEFAULT 0 CHECK (failed_attempts BETWEEN 0 AND 5),
    used_at         TIMESTAMP,
    voided_at       TIMESTAMP
);

CREATE INDEX email_verification_code_user_idx ON email_verification_code (user_id);
