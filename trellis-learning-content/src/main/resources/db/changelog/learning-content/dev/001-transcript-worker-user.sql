--liquibase formatted sql

--changeset trellis:learning-content-dev-001-transcript-worker-user
--comment: LOCAL ONLY (included from db.changelog-dev.yaml, never from the shared schema). The account the
--comment: transcript worker delegates to through X-Internal-Key + X-User-Id (docs/tasks/TL-7). It has no
--comment: user_password row, so it cannot sign in with a password; the internal key is the only way in, and
--comment: it has no committed default. A deployed environment creates a real service account instead.
INSERT INTO users (email, display_name, status, email_verified_at, created_at, updated_at) VALUES
    ('transcript-worker@example.test', 'Dev Transcript Worker', 'ACTIVE',
     TIMESTAMPTZ '2026-12-09 00:00:00+00', TIMESTAMPTZ '2026-12-09 00:00:00+00',
     TIMESTAMPTZ '2026-12-09 00:00:00+00');
--rollback DELETE FROM users WHERE email = 'transcript-worker@example.test';

--changeset trellis:learning-content-dev-002-transcript-worker-grant
INSERT INTO role_grant (subject_type, subject_id, role_id, scope_type, scope_id, granted_at, granted_by) VALUES
    ('USER', (SELECT id::text FROM users WHERE email = 'transcript-worker@example.test'),
     (SELECT id FROM role WHERE tenant_id IS NULL AND name = 'transcript-worker'), '*', '*',
     TIMESTAMPTZ '2026-12-09 00:00:00+00', 'liquibase:dev-seed');
--rollback DELETE FROM role_grant WHERE subject_type = 'USER' AND subject_id = (SELECT id::text FROM users WHERE email = 'transcript-worker@example.test') AND granted_by = 'liquibase:dev-seed';
