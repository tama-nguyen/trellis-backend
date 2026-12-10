--liquibase formatted sql

--changeset trellis:learning-content-006-video-practice-answer
--comment: Every answered practice exercise of the video feature (docs/tasks/TL-7), kept for the learner's
--comment: progress, review scheduling and lesson building later. Only answered exercises are written.
--comment: The learner is user_id once sign-in exists for these routes; until then learner_key, a random id
--comment: the browser keeps, stands in and is attached to the account at sign-in. At least one is present.
CREATE SEQUENCE video_practice_answer_id_seq INCREMENT BY 1;
CREATE TABLE video_practice_answer (
    id               BIGINT DEFAULT nextval('video_practice_answer_id_seq') PRIMARY KEY,
    user_id          BIGINT,
    learner_key      UUID,
    youtube_video_id VARCHAR(11)  NOT NULL,
    transcript_id    BIGINT,
    language         VARCHAR(35)  NOT NULL,
    exercise_kind    VARCHAR(32)  NOT NULL,
    segment_start_ms BIGINT       NOT NULL,
    segment_end_ms   BIGINT       NOT NULL,
    sentence         VARCHAR(1000) NOT NULL,
    answers          JSONB        NOT NULL,
    correct_count    INTEGER      NOT NULL,
    total_count      INTEGER      NOT NULL,
    score            INTEGER      NOT NULL,
    answered_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_video_practice_answer_learner CHECK (user_id IS NOT NULL OR learner_key IS NOT NULL),
    CONSTRAINT ck_video_practice_answer_kind CHECK (
        exercise_kind IN ('FILL_BLANK', 'DICTATION', 'SHADOWING')),
    CONSTRAINT ck_video_practice_answer_segment CHECK (
        segment_start_ms >= 0 AND segment_end_ms > segment_start_ms),
    CONSTRAINT ck_video_practice_answer_counts CHECK (
        correct_count >= 0 AND total_count >= correct_count AND score BETWEEN 0 AND 100),
    CONSTRAINT ck_video_practice_answer_answers CHECK (jsonb_typeof(answers) = 'array')
);
-- A learner's history, newest first: the access pattern of progress and review screens.
CREATE INDEX ix_video_practice_answer_user ON video_practice_answer (user_id, answered_at DESC)
    WHERE user_id IS NOT NULL;
CREATE INDEX ix_video_practice_answer_learner_key ON video_practice_answer (learner_key, answered_at DESC)
    WHERE learner_key IS NOT NULL;
--rollback DROP TABLE video_practice_answer; DROP SEQUENCE video_practice_answer_id_seq;
