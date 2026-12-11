package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.application.video.port.TranslationRequestRepository;
import io.trellis.learningcontent.domain.video.model.TranslationRequest;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.infrastructure.persistence.entity.VideoTranslationRequestEntity;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** Implements the translation request port with native, version-guarded statements. */
@Repository
@RequiredArgsConstructor
class JpaTranslationRequestRepository implements TranslationRequestRepository {
  private final VideoTranslationRequestJpaRepository requests;

  @Override
  public Optional<TranslationRequest> find(
      final long transcriptId, final LanguageCode targetLanguage) {
    return requests.findByTarget(transcriptId, targetLanguage.value()).map(this::toDomain);
  }

  @Override
  public Optional<TranslationRequest> createIfAbsent(final TranslationRequest request) {
    return requests
        .insertIfAbsent(
            request.transcriptId(),
            request.targetLanguage().value(),
            request.status().name(),
            request.requestedAt(),
            request.version())
        .map(
            id ->
                new TranslationRequest(
                    id,
                    request.transcriptId(),
                    request.targetLanguage(),
                    request.status(),
                    request.failureCode(),
                    request.requestedAt(),
                    request.completedAt(),
                    request.version()));
  }

  @Override
  public boolean updateIfVersionMatches(final TranslationRequest next) {
    return requests.updateIfVersionMatches(
            next.id(),
            next.status().name(),
            next.failureCode() == null ? null : next.failureCode().name(),
            next.requestedAt(),
            next.completedAt(),
            next.version(),
            next.version() - 1)
        > 0;
  }

  private TranslationRequest toDomain(final VideoTranslationRequestEntity row) {
    return new TranslationRequest(
        row.getId(),
        row.getTranscriptId(),
        new LanguageCode(row.getTargetLanguage()),
        row.getStatus(),
        row.getFailureCode(),
        row.getRequestedAt(),
        row.getCompletedAt(),
        row.getVersion());
  }
}
