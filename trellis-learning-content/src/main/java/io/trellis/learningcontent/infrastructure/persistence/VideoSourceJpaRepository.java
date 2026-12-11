package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.infrastructure.persistence.entity.VideoSourceEntity;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Native SQL over {@code video_source} (ADR 0004). */
public interface VideoSourceJpaRepository extends JpaRepository<VideoSourceEntity, Long> {

  /**
   * Returns the id of the video's row, creating it on first sight. The no-op {@code DO UPDATE} is
   * what makes {@code RETURNING} yield the id on conflict too; {@code DO NOTHING} would return
   * nothing and force a second, racy select.
   */
  @Query(
      value =
          """
          INSERT INTO video_source (youtube_video_id, created_at, updated_at)
          VALUES (:youtubeVideoId, :now, :now)
          ON CONFLICT ON CONSTRAINT uq_video_source_youtube_video_id
          DO UPDATE SET youtube_video_id = EXCLUDED.youtube_video_id
          RETURNING id
          """,
      nativeQuery = true)
  long upsertAndGetId(@Param("youtubeVideoId") String youtubeVideoId, @Param("now") Instant now);

  @Query(
      value = "SELECT s.* FROM video_source s WHERE s.youtube_video_id = :youtubeVideoId",
      nativeQuery = true)
  Optional<VideoSourceEntity> findByYoutubeVideoId(@Param("youtubeVideoId") String youtubeVideoId);

  /**
   * Only overwrites what the worker actually reported, so a failure never blanks known metadata.
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
          UPDATE video_source
             SET title = COALESCE(:title, title),
                 channel_name = COALESCE(:channelName, channel_name),
                 updated_at = :now
           WHERE id = :id
          """,
      nativeQuery = true)
  int updateMetadata(
      @Param("id") Long id,
      @Param("title") String title,
      @Param("channelName") String channelName,
      @Param("now") Instant now);
}
