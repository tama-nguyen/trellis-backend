--liquibase formatted sql

--changeset trellis:identity-005-auth-method-settings
--comment: Singleton sign-in method toggles (password and Google via OIDC) with revision history and
--comment: anti-lockout constraint (docs/tasks/TL-7/plan-video-learner-account-and-progress.md, §2.2).
CREATE TABLE auth_method_setting (
    id               SMALLINT     PRIMARY KEY CHECK (id = 1),
    password_enabled BOOLEAN      NOT NULL,
    google_enabled   BOOLEAN      NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL,
    updated_by       VARCHAR(200) NOT NULL,
    version          BIGINT       NOT NULL,
    CONSTRAINT ck_auth_method_setting_at_least_one CHECK (password_enabled OR google_enabled)
);

INSERT INTO auth_method_setting (id, password_enabled, google_enabled, updated_at, updated_by, version)
VALUES (1, TRUE, FALSE, CURRENT_TIMESTAMP, 'system', 1);

CREATE SEQUENCE auth_method_setting_history_id_seq INCREMENT BY 1;
CREATE TABLE auth_method_setting_history (
    id               BIGINT DEFAULT nextval('auth_method_setting_history_id_seq') PRIMARY KEY,
    revision         BIGINT       NOT NULL,
    password_enabled BOOLEAN      NOT NULL,
    google_enabled   BOOLEAN      NOT NULL,
    reason           VARCHAR(500) NOT NULL,
    changed_by       VARCHAR(200) NOT NULL,
    changed_at       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_auth_method_setting_history_revision UNIQUE (revision)
);

INSERT INTO auth_method_setting_history (revision, password_enabled, google_enabled, reason, changed_by, changed_at)
VALUES (1, TRUE, FALSE, 'Initial platform default', 'system', CURRENT_TIMESTAMP);

INSERT INTO role_permission (role_id, permission) VALUES
    ('0193a5c0-0001-7000-8000-000000000001', 'settings:read'),
    ('0193a5c0-0001-7000-8000-000000000001', 'settings:write')
ON CONFLICT (role_id, permission) DO NOTHING;
--rollback DELETE FROM role_permission WHERE permission IN ('settings:read', 'settings:write');
--rollback DROP TABLE auth_method_setting_history; DROP SEQUENCE auth_method_setting_history_id_seq;
--rollback DROP TABLE auth_method_setting;
