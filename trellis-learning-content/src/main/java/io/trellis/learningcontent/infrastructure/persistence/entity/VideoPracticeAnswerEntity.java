package io.trellis.learningcontent.infrastructure.persistence.entity;

import io.trellis.learningcontent.api.dto.PracticeExerciseKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Row of {@code video_practice_answer} without its JSONB column. Rows are appended by a native
 * insert (the JSONB cast), so the entity has no id generator; it exists for the future history
 * reads.
 */
@Entity
@Table(name = "video_practice_answer")
@Getter
@Setter
@NoArgsConstructor
public class VideoPracticeAnswerEntity {

  @Id
  @Column(name = "id", nullable = false)
  private Long id;

  @Column(name = "user_id")
  private Long userId;

  @Column(name = "learner_key")
  private UUID learnerKey;

  @Column(name = "youtube_video_id", nullable = false, length = 11)
  private String youtubeVideoId;

  @Column(name = "transcript_id")
  private Long transcriptId;

  @Column(name = "language", nullable = false, length = 35)
  private String language;

  @Enumerated(EnumType.STRING)
  @Column(name = "exercise_kind", nullable = false, length = 32)
  private PracticeExerciseKind exerciseKind;

  @Column(name = "segment_start_ms", nullable = false)
  private long segmentStartMs;

  @Column(name = "segment_end_ms", nullable = false)
  private long segmentEndMs;

  @Column(name = "sentence", nullable = false, length = 1000)
  private String sentence;

  @Column(name = "correct_count", nullable = false)
  private int correctCount;

  @Column(name = "total_count", nullable = false)
  private int totalCount;

  @Column(name = "score", nullable = false)
  private int score;

  @Column(name = "answered_at", nullable = false)
  private Instant answeredAt;
}
