package io.trellis.learningcontent.application.video.port;

import io.trellis.learningcontent.domain.video.model.TranscriptTranslation;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import java.util.List;
import java.util.Optional;

/** Port to {@code video_transcript_translation}. Runs inside the caller's transaction. */
public interface TranscriptTranslationRepository {
  Optional<TranscriptTranslation> find(long transcriptId, LanguageCode targetLanguage);

  /** Target languages stored for the transcript, sorted. */
  List<String> targetsOf(long transcriptId);

  /**
   * Saves the translation unless one for the same transcript and language exists. The unique key
   * decides, so the first translation saved is kept.
   *
   * @return the saved translation, or empty when one already existed
   */
  Optional<TranscriptTranslation> createIfAbsent(TranscriptTranslation translation);
}
