-- Spec 003: accounts with a confirmed phone; businesses are added after registration.
-- The app is not in production: existing development data is discarded (research §6).

-- 1. Empty every data table
TRUNCATE booking, availability_block, opening_hours, service, business_access, business,
         email_verification_code, password_reset_token, app_user RESTART IDENTITY CASCADE;

-- 2. Accounts (data-model.md → AppUser)
ALTER TABLE app_user
    ADD COLUMN full_name       VARCHAR(120) NOT NULL CHECK (length(full_name) BETWEEN 2 AND 120),
    ADD COLUMN phone           VARCHAR(10)  NOT NULL UNIQUE CHECK (phone ~ '^(809|829|849)[0-9]{7}$'),
    ADD COLUMN document_type   VARCHAR(10)  CHECK (document_type IN ('CEDULA', 'PASSPORT')),
    ADD COLUMN document_number VARCHAR(20),
    ADD COLUMN phone_verified  BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT app_user_document_required CHECK (role = 'ADMIN' OR document_type IS NOT NULL),
    ADD CONSTRAINT app_user_document_pair CHECK ((document_type IS NULL) = (document_number IS NULL)),
    ADD CONSTRAINT app_user_document_format CHECK (
        document_type IS NULL
        OR (document_type = 'CEDULA' AND document_number ~ '^[0-9]{11}$')
        OR (document_type = 'PASSPORT' AND document_number ~ '^[A-Z0-9]{6,20}$'));

ALTER TABLE app_user DROP CONSTRAINT app_user_email_key;
CREATE UNIQUE INDEX app_user_active_email_idx ON app_user (email) WHERE phone_verified;
CREATE UNIQUE INDEX app_user_active_document_idx ON app_user (document_type, document_number) WHERE phone_verified;
ALTER TABLE app_user ALTER COLUMN email_verified SET DEFAULT FALSE;

-- 3. One code table for the three purposes (data-model.md → VerificationCode)
ALTER TABLE email_verification_code RENAME TO verification_code;
ALTER TABLE verification_code
    ADD COLUMN purpose VARCHAR(20) NOT NULL CHECK (purpose IN ('PHONE', 'EMAIL', 'PASSWORD_RESET')),
    ADD COLUMN channel VARCHAR(10) NOT NULL CHECK (channel IN ('WHATSAPP', 'SMS', 'EMAIL'));
DROP INDEX email_verification_code_user_idx;
CREATE INDEX verification_code_user_purpose_idx ON verification_code (user_id, purpose);

-- 4. Businesses (data-model.md → Business)
ALTER TABLE business
    ADD COLUMN address VARCHAR(200) NOT NULL CHECK (length(trim(address)) > 0),
    ADD COLUMN rnc     VARCHAR(11) CHECK (rnc ~ '^([0-9]{9}|[0-9]{11})$'),
    DROP COLUMN pending_verification;

-- 5. Optional service price (data-model.md → ServiceOffering); the >= 0 check stays
ALTER TABLE service ALTER COLUMN price DROP NOT NULL;

-- 6. Password reset now uses verification_code (purpose PASSWORD_RESET)
DROP TABLE password_reset_token;
