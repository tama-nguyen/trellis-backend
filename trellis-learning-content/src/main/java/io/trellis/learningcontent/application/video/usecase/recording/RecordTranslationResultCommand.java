package io.trellis.learningcontent.application.video.usecase.recording;

import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.api.dto.TranslationFailureCode;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import java.util.List;

/**
 * The worker's answer to a translation request.
 *
 * @param failureCode required when {@code outcome} is {@code FAILED}
 * @param segments required when {@code outcome} is {@code READY}: one per transcript segment
 */
public record RecordTranslationResultCommand(
    TranscriptOutcome outcome,
    TranslationFailureCode failureCode,
    List<TranscriptSegment> segments) {
  public RecordTranslationResultCommand {
    segments = segments == null ? List.of() : List.copyOf(segments);
  }
}
