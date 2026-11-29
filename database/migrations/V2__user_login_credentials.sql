-- Add password-based sign-in fields without changing the already-applied V1 schema.
-- Run once against cybercrime_case_management before enabling the Java API.

ALTER TABLE app_user
    ADD COLUMN login_email VARCHAR(254) NULL,
    ADD COLUMN password_salt BINARY(16) NULL,
    ADD COLUMN password_hash BINARY(32) NULL,
    ADD COLUMN password_iterations INT UNSIGNED NULL,
    ADD UNIQUE KEY uq_app_user_login_email (login_email),
    ADD CONSTRAINT ck_app_user_credentials CHECK (
        (password_salt IS NULL AND password_hash IS NULL AND password_iterations IS NULL)
        OR
        (password_salt IS NOT NULL AND password_hash IS NOT NULL
         AND password_iterations BETWEEN 100000 AND 1000000)
    );
