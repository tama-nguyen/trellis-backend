package io.trellis.learningcontent.application.video.usecase.recording;

import io.trellis.learningcontent.api.dto.TranscriptFailureCode;
import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.domain.video.value.CaptionTrack;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import io.trellis.learningcontent.domain.video.value.VideoMetadata;
import java.util.List;

/**
 * What the worker reports. Which fields must be present depends on {@code outcome}; the validator
 * enforces it, so the command itself only normalises absent lists to empty ones.
 */
public record RecordTranscriptResultCommand(
    TranscriptOutcome outcome,
    TranscriptFailureCode failureCode,
    VideoMetadata video,
    CaptionTrack track,
    List<TranscriptSegment> segments,
    List<TranscriptSegment> translation) {
  public RecordTranscriptResultCommand {
    segments = segments == null ? List.of() : List.copyOf(segments);
    translation = translation == null ? List.of() : List.copyOf(translation);
  }
}
