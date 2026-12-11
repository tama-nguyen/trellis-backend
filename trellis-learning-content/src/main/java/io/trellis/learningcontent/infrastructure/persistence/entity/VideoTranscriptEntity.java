package io.trellis.learningcontent.infrastructure.persistence.entity;

import io.trellis.learningcontent.api.dto.CaptionTrackKind;
import io.trellis.learningcontent.api.dto.TranscriptFailureCode;
import io.trellis.learningcontent.api.dto.TranscriptStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Row of {@code video_transcript}, without its two JSONB columns. They hold up to a few hundred
 * kilobytes, so the adapter reads and writes them with their own native statements instead of
 * carrying them through every lookup. Rows are inserted by a native {@code ON CONFLICT} statement
 * because the unique key, not a prior select, has to decide the winner of concurrent requests.
 *
 * <p>{@code version} is a plain column, not {@code @Version}: the aggregate decides when it
 * advances and the update statement checks it.
 */
@Entity
@Table(name = "video_transcript")
@Getter
@Setter
@NoArgsConstructor
public class VideoTranscriptEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "video_transcript_ids")
  @SequenceGenerator(
      name = "video_transcript_ids",
      sequenceName = "video_transcript_id_seq",
      allocationSize = 1)
  @Column(name = "id", nullable = false)
  private Long id;

  @Column(name = "video_source_id", nullable = false)
  private Long videoSourceId;

  @Column(name = "requested_language", nullable = false, length = 35)
  private String requestedLanguage;

  @Column(name = "translate_to", length = 35)
  private String translateTo;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 16)
  private TranscriptStatus status;

  @Enumerated(EnumType.STRING)
  @Column(name = "failure_code", length = 32)
  private TranscriptFailureCode failureCode;

  @Enumerated(EnumType.STRING)
  @Column(name = "track_kind", length = 16)
  private CaptionTrackKind trackKind;

  @Column(name = "source_language", length = 35)
  private String sourceLanguage;

  @Column(name = "requested_at", nullable = false)
  private Instant requestedAt;

  @Column(name = "completed_at")
  private Instant completedAt;

  @Column(name = "version", nullable = false)
  private long version;
}
