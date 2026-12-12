--liquibase formatted sql

--changeset trellis:learning-content-009-video-study-roles
--comment: Grants video-study:use to learner (the default role for native accounts) and platform-admin
--comment: (docs/tasks/TL-7/plan-video-learner-account-and-progress.md, Phase 1).
INSERT INTO role_permission (role_id, permission) VALUES
    ('0193a5c0-0001-7000-8000-000000000002', 'video-study:use'),
    ('0193a5c0-0001-7000-8000-000000000001', 'video-study:use')
ON CONFLICT (role_id, permission) DO NOTHING;
--rollback DELETE FROM role_permission WHERE permission = 'video-study:use';
