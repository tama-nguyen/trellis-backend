package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.infrastructure.persistence.entity.VideoTranscriptEntity;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Native SQL over {@code video_transcript} (ADR 0004). */
public interface VideoTranscriptJpaRepository extends JpaRepository<VideoTranscriptEntity, Long> {

  /** The two JSONB columns as text, read apart from the scalar row (see the entity). */
  interface Documents {
    String getSegments();

    String getTranslation();
  }

  @Query(
      value =
          """
          SELECT t.* FROM video_transcript t
           WHERE t.video_source_id = :videoSourceId
             AND t.requested_language = :language
             AND t.translate_to IS NOT DISTINCT FROM CAST(:translateTo AS varchar)
          """,
      nativeQuery = true)
  Optional<VideoTranscriptEntity> findByRequest(
      @Param("videoSourceId") Long videoSourceId,
      @Param("language") String language,
      @Param("translateTo") String translateTo);

  @Query(
      value =
          """
          SELECT CAST(t.segments AS text) AS segments, CAST(t.translation AS text) AS translation
            FROM video_transcript t
           WHERE t.id = :id
          """,
      nativeQuery = true)
  Optional<Documents> findDocuments(@Param("id") Long id);

  /**
   * Inserts a {@code PENDING} row unless the request's unique key exists, and returns its id only
   * when it did insert. Concurrent first requests block on the unique index until the first one
   * commits, then take the conflict branch and get nothing back.
   */
  @Query(
      value =
          """
          INSERT INTO video_transcript
                 (video_source_id, requested_language, translate_to, status,
                  requested_at, version)
          VALUES (:videoSourceId, :language, :translateTo, 'PENDING', :requestedAt, 1)
          ON CONFLICT ON CONSTRAINT uq_video_transcript_request DO NOTHING
          RETURNING id
          """,
      nativeQuery = true)
  Optional<Long> insertIfAbsent(
      @Param("videoSourceId") Long videoSourceId,
      @Param("language") String language,
      @Param("translateTo") String translateTo,
      @Param("requestedAt") Instant requestedAt);

  /** Optimistic write: the row moves only if it still holds the version the caller read. */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
          UPDATE video_transcript
             SET status = :status,
                 failure_code = :failureCode,
                 track_kind = :trackKind,
                 source_language = :sourceLanguage,
                 segments = CAST(:segments AS jsonb),
                 translation = CAST(:translation AS jsonb),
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
      @Param("trackKind") String trackKind,
      @Param("sourceLanguage") String sourceLanguage,
      @Param("segments") String segments,
      @Param("translation") String translation,
      @Param("requestedAt") Instant requestedAt,
      @Param("completedAt") Instant completedAt,
      @Param("version") long version,
      @Param("expectedVersion") long expectedVersion);
}
