--liquibase formatted sql

--changeset trellis:learning-content-007-video-translation-request
--comment: Server-side translation of a ready transcript (docs/tasks/TL-7): browsers without an on-device
--comment: translator (Safari, every iOS browser, Firefox) ask the server, a worker translates the whole
--comment: transcript once and stores it in video_transcript_translation for every learner. One request row
--comment: per (transcript, target language) keeps concurrent asks to one job; version guards the worker's
--comment: answer against a retry. No foreign key: the row names its transcript by id only (ADR 0004).
CREATE SEQUENCE video_translation_request_id_seq INCREMENT BY 1;
CREATE TABLE video_translation_request (
    id              BIGINT DEFAULT nextval('video_translation_request_id_seq') PRIMARY KEY,
    transcript_id   BIGINT       NOT NULL,
    target_language VARCHAR(35)  NOT NULL,
    status          VARCHAR(16)  NOT NULL,
    failure_code    VARCHAR(32),
    requested_at    TIMESTAMPTZ  NOT NULL,
    completed_at    TIMESTAMPTZ,
    version         BIGINT       NOT NULL,
    CONSTRAINT uq_video_translation_request UNIQUE (transcript_id, target_language),
    CONSTRAINT ck_video_translation_request_status CHECK (status IN ('PENDING', 'READY', 'FAILED')),
    CONSTRAINT ck_video_translation_request_failure CHECK (
        (status = 'FAILED') = (failure_code IS NOT NULL)),
    CONSTRAINT ck_video_translation_request_failure_code CHECK (
        failure_code IS NULL OR failure_code IN ('NOT_CONFIGURED', 'OUTPUT_INVALID', 'UPSTREAM_ERROR'))
);
ALTER TABLE video_transcript_translation DROP CONSTRAINT ck_video_transcript_translation_engine;
ALTER TABLE video_transcript_translation ADD CONSTRAINT ck_video_transcript_translation_engine
    CHECK (engine IN ('BROWSER_ON_DEVICE', 'SERVER_MACHINE'));
--rollback ALTER TABLE video_transcript_translation DROP CONSTRAINT ck_video_transcript_translation_engine;
--rollback ALTER TABLE video_transcript_translation ADD CONSTRAINT ck_video_transcript_translation_engine CHECK (engine IN ('BROWSER_ON_DEVICE'));
--rollback DROP TABLE video_translation_request; DROP SEQUENCE video_translation_request_id_seq;
