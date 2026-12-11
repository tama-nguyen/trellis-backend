package io.trellis.learningcontent.application.video.usecase.translating;

import io.trellis.learningcontent.api.dto.TranslationEngine;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import java.util.List;

/** A browser's translation of a ready transcript into {@code targetLanguage}. */
public record SaveTranscriptTranslationCommand(
    String targetLanguage, TranslationEngine engine, List<TranscriptSegment> segments) {
  public SaveTranscriptTranslationCommand {
    segments = segments == null ? List.of() : List.copyOf(segments);
  }
}
