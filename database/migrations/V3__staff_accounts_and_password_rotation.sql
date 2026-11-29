-- Staff metadata and mandatory password rotation for provisioned staff accounts.
-- Apply after V2__user_login_credentials.sql.

ALTER TABLE app_user
    ADD COLUMN team_code VARCHAR(16) NULL,
    ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT ck_app_user_team_code CHECK (
        team_code IS NULL OR team_code IN ('TEAM_1','TEAM_2','TEAM_3','TEAM_4')
    );
