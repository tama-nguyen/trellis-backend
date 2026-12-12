--liquibase formatted sql

--changeset trellis:learning-content-008-video-learner
--comment: Video learner row mapped 1-1 to Actor.id() (native decimal id or oidc-user:<sha256>), so both
--comment: native and external principals own study data, time zone and review limits without coupling
--comment: learning-content to identity (docs/tasks/TL-7/plan-video-learner-account-and-progress.md, X1).
--comment: Also switches video_practice_answer from anonymous/dev user_id+learner_key to learner_id and
--comment: study_date (decision Q3 = B: videoTranscripts was off outside dev, so only local dev rows
--comment: existed), and records contributed_by_learner_id on video_transcript_translation.
CREATE SEQUENCE video_learner_id_seq INCREMENT BY 1;
CREATE TABLE video_learner (
    id                 BIGINT DEFAULT nextval('video_learner_id_seq') PRIMARY KEY,
    subject            VARCHAR(200) NOT NULL,
    time_zone          VARCHAR(64)  NOT NULL,
    daily_new_limit    INTEGER      NOT NULL DEFAULT 20,
    daily_review_limit INTEGER      NOT NULL DEFAULT 200,
    current_streak     INTEGER      NOT NULL DEFAULT 0,
    longest_streak     INTEGER      NOT NULL DEFAULT 0,
    last_study_date    DATE,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL,
    CONSTRAINT uq_video_learner_subject UNIQUE (subject),
    CONSTRAINT ck_video_learner_limits CHECK (
        daily_new_limit BETWEEN 0 AND 500 AND daily_review_limit BETWEEN 0 AND 2000),
    CONSTRAINT ck_video_learner_streaks CHECK (
        current_streak >= 0 AND longest_streak >= current_streak)
);

DELETE FROM video_practice_answer;
ALTER TABLE video_practice_answer DROP CONSTRAINT ck_video_practice_answer_learner;
DROP INDEX ix_video_practice_answer_user;
DROP INDEX ix_video_practice_answer_learner_key;
ALTER TABLE video_practice_answer DROP COLUMN user_id;
ALTER TABLE video_practice_answer DROP COLUMN learner_key;
ALTER TABLE video_practice_answer ADD COLUMN learner_id BIGINT NOT NULL;
ALTER TABLE video_practice_answer ADD COLUMN study_date DATE NOT NULL;
-- Table is empty at Phase 1 cutover; large populated tables would require CONCURRENTLY outside a transaction.
CREATE INDEX ix_video_practice_answer_learner
    ON video_practice_answer (learner_id, answered_at DESC, id DESC);
CREATE INDEX ix_video_practice_answer_learner_video
    ON video_practice_answer (learner_id, youtube_video_id, answered_at DESC);

ALTER TABLE video_transcript_translation ADD COLUMN contributed_by_learner_id BIGINT;
--rollback ALTER TABLE video_transcript_translation DROP COLUMN contributed_by_learner_id;
--rollback DROP INDEX ix_video_practice_answer_learner_video;
--rollback DROP INDEX ix_video_practice_answer_learner;
--rollback DELETE FROM video_practice_answer;
--rollback ALTER TABLE video_practice_answer DROP COLUMN study_date;
--rollback ALTER TABLE video_practice_answer DROP COLUMN learner_id;
--rollback ALTER TABLE video_practice_answer ADD COLUMN user_id BIGINT;
--rollback ALTER TABLE video_practice_answer ADD COLUMN learner_key UUID;
--rollback ALTER TABLE video_practice_answer ADD CONSTRAINT ck_video_practice_answer_learner CHECK (user_id IS NOT NULL OR learner_key IS NOT NULL);
--rollback CREATE INDEX ix_video_practice_answer_user ON video_practice_answer (user_id, answered_at DESC) WHERE user_id IS NOT NULL;
--rollback CREATE INDEX ix_video_practice_answer_learner_key ON video_practice_answer (learner_key, answered_at DESC) WHERE learner_key IS NOT NULL;
--rollback DROP TABLE video_learner; DROP SEQUENCE video_learner_id_seq;
