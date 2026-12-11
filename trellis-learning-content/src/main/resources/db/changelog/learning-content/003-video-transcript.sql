--liquibase formatted sql

--changeset trellis:learning-content-003-video-transcript
--comment: Shared transcript cache of the video feature (docs/tasks/TL-7). video_source is one row per YouTube
--comment: video; video_transcript is one row per (video, language, translation target), so a hundred learners
--comment: pasting the same link cost one upstream fetch. No foreign keys between aggregates: the transcript
--comment: names its source by id only (ADR 0004).
CREATE SEQUENCE video_source_id_seq INCREMENT BY 1;
CREATE TABLE video_source (
    id               BIGINT DEFAULT nextval('video_source_id_seq') PRIMARY KEY,
    youtube_video_id VARCHAR(11)  NOT NULL,
    title            VARCHAR(500),
    channel_name     VARCHAR(300),
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_video_source_youtube_video_id UNIQUE (youtube_video_id)
);

CREATE SEQUENCE video_transcript_id_seq INCREMENT BY 1;
CREATE TABLE video_transcript (
    id                 BIGINT DEFAULT nextval('video_transcript_id_seq') PRIMARY KEY,
    video_source_id    BIGINT       NOT NULL,
    requested_language VARCHAR(35)  NOT NULL,
    translate_to       VARCHAR(35),
    status             VARCHAR(16)  NOT NULL,
    failure_code       VARCHAR(32),
    track_kind         VARCHAR(16),
    source_language    VARCHAR(35),
    segments           JSONB        NOT NULL DEFAULT '[]'::jsonb,
    translation        JSONB        NOT NULL DEFAULT '[]'::jsonb,
    requested_at       TIMESTAMPTZ  NOT NULL,
    completed_at       TIMESTAMPTZ,
    version            BIGINT       NOT NULL,
    -- NULLS NOT DISTINCT: "no translation" is NULL, and two NULLs must still collide, otherwise
    -- concurrent first requests for the same video and language would each insert a row.
    CONSTRAINT uq_video_transcript_request
        UNIQUE NULLS NOT DISTINCT (video_source_id, requested_language, translate_to),
    CONSTRAINT ck_video_transcript_status CHECK (status IN ('PENDING', 'READY', 'FAILED')),
    CONSTRAINT ck_video_transcript_failure_code CHECK (
        (status = 'FAILED') = (failure_code IS NOT NULL)
        AND (failure_code IS NULL OR failure_code IN (
            'NO_CAPTIONS', 'VIDEO_UNAVAILABLE', 'LOGIN_REQUIRED',
            'LANGUAGE_UNAVAILABLE', 'UPSTREAM_BLOCKED', 'UPSTREAM_ERROR'))),
    CONSTRAINT ck_video_transcript_track_kind CHECK (
        track_kind IS NULL OR track_kind IN ('MANUAL', 'GENERATED')),
    CONSTRAINT ck_video_transcript_segments CHECK (
        jsonb_typeof(segments) = 'array' AND jsonb_typeof(translation) = 'array'),
    CONSTRAINT ck_video_transcript_completed CHECK ((status = 'PENDING') = (completed_at IS NULL)),
    CONSTRAINT ck_video_transcript_version CHECK (version >= 1)
);
--rollback DROP TABLE video_transcript; DROP SEQUENCE video_transcript_id_seq; DROP TABLE video_source; DROP SEQUENCE video_source_id_seq;
