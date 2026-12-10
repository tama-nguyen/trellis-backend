--liquibase formatted sql

--changeset trellis:learning-content-005-video-transcript-translation
--comment: Machine translations of a ready transcript, made in a learner's browser (docs/tasks/TL-7,
--comment: plan-tab-listening-asr.md). One row per (transcript, target language): the first translation
--comment: saved is kept, so a later one cannot overwrite it. Segments mirror the transcript's timeline
--comment: one to one. No foreign key: the row names its transcript by id only (ADR 0004).
CREATE SEQUENCE video_transcript_translation_id_seq INCREMENT BY 1;
CREATE TABLE video_transcript_translation (
    id              BIGINT DEFAULT nextval('video_transcript_translation_id_seq') PRIMARY KEY,
    transcript_id   BIGINT       NOT NULL,
    target_language VARCHAR(35)  NOT NULL,
    engine          VARCHAR(32)  NOT NULL,
    segments        JSONB        NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_video_transcript_translation UNIQUE (transcript_id, target_language),
    CONSTRAINT ck_video_transcript_translation_engine CHECK (engine IN ('BROWSER_ON_DEVICE')),
    CONSTRAINT ck_video_transcript_translation_segments CHECK (jsonb_typeof(segments) = 'array')
);
--rollback DROP TABLE video_transcript_translation; DROP SEQUENCE video_transcript_translation_id_seq;
