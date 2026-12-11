package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.infrastructure.persistence.entity.VideoTranslationRequestEntity;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Native SQL over {@code video_translation_request} (ADR 0004). */
public interface VideoTranslationRequestJpaRepository
    extends JpaRepository<VideoTranslationRequestEntity, Long> {

  @Query(
      value =
          """
          SELECT r.* FROM video_translation_request r
           WHERE r.transcript_id = :transcriptId
             AND r.target_language = :targetLanguage
          """,
      nativeQuery = true)
  Optional<VideoTranslationRequestEntity> findByTarget(
      @Param("transcriptId") Long transcriptId, @Param("targetLanguage") String targetLanguage);

  /** Inserts unless the (transcript, language) key exists; returns the id only when it inserted. */
  @Query(
      value =
          """
          INSERT INTO video_translation_request
                 (transcript_id, target_language, status, requested_at, version)
          VALUES (:transcriptId, :targetLanguage, :status, :requestedAt, :version)
          ON CONFLICT ON CONSTRAINT uq_video_translation_request DO NOTHING
          RETURNING id
          """,
      nativeQuery = true)
  Optional<Long> insertIfAbsent(
      @Param("transcriptId") Long transcriptId,
      @Param("targetLanguage") String targetLanguage,
      @Param("status") String status,
      @Param("requestedAt") Instant requestedAt,
      @Param("version") long version);

  @Modifying
  @Query(
      value =
          """
          UPDATE video_translation_request
             SET status = :status,
                 failure_code = :failureCode,
                 requested_at = :requestedAt,
                 completed_at = :completedAt,
                 version = :version
           WHERE id = :id
             AND version = :expectedVersion
          """,
      nativeQuery = true)
  int updateIfVersionMatches(
      @Param("id") Long id,
      @Param("status") String status,
      @Param("failureCode") String failureCode,
      @Param("requestedAt") Instant requestedAt,
      @Param("completedAt") Instant completedAt,
      @Param("version") long version,
      @Param("expectedVersion") long expectedVersion);
}
