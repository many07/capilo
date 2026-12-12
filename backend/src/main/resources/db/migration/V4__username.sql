-- Spec 004: username for every account (data-model.md → AppUser.username).
-- 1. Empty all development data, as V3 did (research §5): there is no production yet.
TRUNCATE booking, availability_block, opening_hours, service, business_access, business,
         verification_code, app_user RESTART IDENTITY CASCADE;

-- 2. Username: lowercase, 3 to 30 characters, starts with a letter.
--    Unique among ALL accounts, active or pending (clarification 2026-12-11), so no WHERE clause.
ALTER TABLE app_user ADD COLUMN username VARCHAR(30) NOT NULL;
ALTER TABLE app_user ADD CONSTRAINT app_user_username_format
    CHECK (username ~ '^[a-z][a-z0-9._]{2,29}$');
CREATE UNIQUE INDEX app_user_username_unique ON app_user (username);
