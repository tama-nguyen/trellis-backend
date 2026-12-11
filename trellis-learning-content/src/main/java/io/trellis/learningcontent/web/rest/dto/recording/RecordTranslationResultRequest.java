package io.trellis.learningcontent.web.rest.dto.recording;

import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.api.dto.TranslationFailureCode;
import io.trellis.learningcontent.application.video.usecase.recording.RecordTranslationResultCommand;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Body of the worker's translation answer. Bean Validation checks shape only; which fields an
 * outcome needs and every size limit belong to {@code RecordTranslationResultValidator}.
 */
public record RecordTranslationResultRequest(
    @NotNull TranscriptOutcome outcome,
    TranslationFailureCode failureCode,
    List<@Valid @NotNull SegmentRequest> segments) {

  public RecordTranslationResultCommand toCommand() {
    return new RecordTranslationResultCommand(
        outcome,
        failureCode,
        segments == null
            ? List.of()
            : segments.stream()
                .map(s -> new TranscriptSegment(s.startMs(), s.endMs(), s.text()))
                .toList());
  }

  public record SegmentRequest(@NotNull Long startMs, @NotNull Long endMs, @NotNull String text) {}
}
