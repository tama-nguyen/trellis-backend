--liquibase formatted sql

--changeset trellis:learning-content-004-video-transcript-worker-role
--comment: The service role of the transcript worker (docs/tasks/TL-7). It holds exactly one permission, so a
--comment: leaked worker credential can record transcript results and do nothing else. The role id is fixed,
--comment: like the system roles of security-004, so seed data can name it without a lookup.
INSERT INTO role (id, tenant_id, name, description, created_at) VALUES
    ('0193a5c0-0001-7000-8000-000000000006', NULL, 'transcript-worker', 'Records video transcript results fetched by the worker', TIMESTAMPTZ '2026-12-09 00:00:00+00')
ON CONFLICT (tenant_id, name) DO NOTHING;
INSERT INTO role_permission (role_id, permission) VALUES
    ('0193a5c0-0001-7000-8000-000000000006', 'video-transcript:record')
ON CONFLICT (role_id, permission) DO NOTHING;
--rollback DELETE FROM role_permission WHERE permission = 'video-transcript:record';
--rollback DELETE FROM role WHERE tenant_id IS NULL AND name = 'transcript-worker';
