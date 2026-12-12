package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.infrastructure.persistence.entity.VideoPracticeAnswerEntity;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Native SQL over {@code video_practice_answer} (ADR 0004). */
public interface VideoPracticeAnswerJpaRepository
    extends JpaRepository<VideoPracticeAnswerEntity, Long> {

  /** Appends an answer; the JSONB column needs a native cast, so this is not {@code save}. */
  @Query(
      value =
          """
          INSERT INTO video_practice_answer
                 (learner_id, youtube_video_id, transcript_id, language, exercise_kind,
                  segment_start_ms, segment_end_ms, sentence, answers, correct_count, total_count,
                  score, answered_at, study_date)
          VALUES (:learnerId, :videoId, :transcriptId, :language, :kind,
                  :startMs, :endMs, :sentence, CAST(:answers AS jsonb), :correctCount, :totalCount,
                  :score, :answeredAt, :studyDate)
          RETURNING id
          """,
      nativeQuery = true)
  Long append(
      @Param("learnerId") long learnerId,
      @Param("videoId") String videoId,
      @Param("transcriptId") Long transcriptId,
      @Param("language") String language,
      @Param("kind") String kind,
      @Param("startMs") long startMs,
      @Param("endMs") long endMs,
      @Param("sentence") String sentence,
      @Param("answers") String answers,
      @Param("correctCount") int correctCount,
      @Param("totalCount") int totalCount,
      @Param("score") int score,
      @Param("answeredAt") Instant answeredAt,
      @Param("studyDate") LocalDate studyDate);
}
