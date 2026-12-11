package io.trellis.learningcontent.infrastructure.persistence.entity;

import io.trellis.learningcontent.api.dto.TranscriptStatus;
import io.trellis.learningcontent.api.dto.TranslationFailureCode;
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
 * Row of {@code video_translation_request}. Inserted by a native {@code ON CONFLICT} statement and
 * updated by a version-guarded native statement, so the entity has no id generator.
 */
@Entity
@Table(name = "video_translation_request")
@Getter
@Setter
@NoArgsConstructor
public class VideoTranslationRequestEntity {

  @Id
  @Column(name = "id", nullable = false)
  private Long id;

  @Column(name = "transcript_id", nullable = false)
  private Long transcriptId;

  @Column(name = "target_language", nullable = false, length = 35)
  private String targetLanguage;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 16)
  private TranscriptStatus status;

  @Enumerated(EnumType.STRING)
  @Column(name = "failure_code", length = 32)
  private TranslationFailureCode failureCode;

  @Column(name = "requested_at", nullable = false)
  private Instant requestedAt;

  @Column(name = "completed_at")
  private Instant completedAt;

  @Column(name = "version", nullable = false)
  private Long version;
}
