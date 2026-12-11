package io.trellis.learningcontent.application.video.port;

import io.trellis.learningcontent.domain.video.model.TranslationRequest;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import java.util.Optional;

/** Port to {@code video_translation_request}. Runs inside the caller's transaction. */
public interface TranslationRequestRepository {
  Optional<TranslationRequest> find(long transcriptId, LanguageCode targetLanguage);

  /**
   * Saves the request unless one for the same transcript and language exists; the unique key
   * decides, so concurrent asks start one job.
   *
   * @return the saved request, or empty when one already existed
   */
  Optional<TranslationRequest> createIfAbsent(TranslationRequest request);

  /** Writes {@code next} when the row still has its version; the stored version then moves on. */
  boolean updateIfVersionMatches(TranslationRequest next);
}
