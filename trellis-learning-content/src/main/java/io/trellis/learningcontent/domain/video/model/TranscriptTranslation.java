package io.trellis.learningcontent.domain.video.model;

import io.trellis.learningcontent.api.dto.TranslationEngine;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A machine translation of one ready transcript into one language. Its segments mirror the
 * transcript's timeline one to one, so the study screen can show the pair line by line.
 *
 * @param id null before it is saved
 * @param contributedByLearnerId the learner whose browser translated it; null for a server
 *     translation
 */
public record TranscriptTranslation(
    Long id,
    long transcriptId,
    LanguageCode targetLanguage,
    TranslationEngine engine,
    List<TranscriptSegment> segments,
    Instant createdAt,
    Long contributedByLearnerId) {

  public TranscriptTranslation {
    Objects.requireNonNull(targetLanguage, "targetLanguage");
    Objects.requireNonNull(engine, "engine");
    Objects.requireNonNull(createdAt, "createdAt");
    segments = List.copyOf(segments);
  }
}
