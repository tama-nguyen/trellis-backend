package io.trellis.learningcontent.infrastructure.persistence.entity;

import io.trellis.learningcontent.api.dto.TranslationEngine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Row of {@code video_transcript_translation}, without its JSONB column, which the adapter reads
 * and writes with native statements (as for {@code video_transcript}). Rows are inserted by a
 * native {@code ON CONFLICT} statement, so the entity has no id generator.
 */
@Entity
@Table(name = "video_transcript_translation")
@Getter
@Setter
@NoArgsConstructor
public class VideoTranscriptTranslationEntity {

  @Id
  @Column(name = "id", nullable = false)
  private Long id;

  @Column(name = "transcript_id", nullable = false)
  private Long transcriptId;

  @Column(name = "target_language", nullable = false, length = 35)
  private String targetLanguage;

  @Enumerated(EnumType.STRING)
  @Column(name = "engine", nullable = false, length = 32)
  private TranslationEngine engine;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "contributed_by_learner_id")
  private Long contributedByLearnerId;
}
