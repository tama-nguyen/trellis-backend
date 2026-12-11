package io.trellis.learningcontent.web.rest.dto.translating;

import io.trellis.learningcontent.api.dto.TranslationEngine;
import io.trellis.learningcontent.application.video.usecase.translating.SaveTranscriptTranslationCommand;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Body of a translation upload; shape only, the rules are the application layer's. */
public record SaveTranslationRequest(
    @NotNull TranslationEngine engine, @NotNull List<@Valid @NotNull SegmentRequest> segments) {

  public SaveTranscriptTranslationCommand toCommand(final String targetLanguage) {
    return new SaveTranscriptTranslationCommand(
        targetLanguage,
        engine,
        segments.stream()
            .map(s -> new TranscriptSegment(s.startMs(), s.endMs(), s.text()))
            .toList());
  }

  public record SegmentRequest(@NotNull Long startMs, @NotNull Long endMs, @NotNull String text) {}
}
