package io.trellis.learningcontent.application.video.support;

import io.trellis.learningcontent.api.error.VideoErrors;
import io.trellis.learningcontent.application.video.port.TranslationRequestRepository;
import io.trellis.learningcontent.domain.video.model.TranslationRequest;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Loads the translation request of a transcript and language, shared by reading it and recording
 * the worker's answer so both treat an unknown pair as not found.
 */
@Service
@RequiredArgsConstructor
public class TranslationRequestLoader {
  private final TranslationRequestRepository requestRepository;

  public TranslationRequest load(final VideoTranscript transcript, final String language) {
    if (!LanguageCode.isSupported(language)) {
      throw VideoErrors.translationRequestNotFound(String.valueOf(transcript.id()), language);
    }
    return requestRepository
        .find(transcript.id(), new LanguageCode(language))
        .orElseThrow(
            () ->
                VideoErrors.translationRequestNotFound(String.valueOf(transcript.id()), language));
  }
}
