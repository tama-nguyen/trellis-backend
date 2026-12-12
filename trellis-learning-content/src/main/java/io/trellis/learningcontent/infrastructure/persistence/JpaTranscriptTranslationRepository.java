package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.application.video.port.TranscriptTranslationRepository;
import io.trellis.learningcontent.domain.video.model.TranscriptTranslation;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import io.trellis.learningcontent.infrastructure.persistence.entity.VideoTranscriptTranslationEntity;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Implements the translation port; creation is a native {@code ON CONFLICT} insert. */
@Repository
@RequiredArgsConstructor
class JpaTranscriptTranslationRepository implements TranscriptTranslationRepository {
  private static final TypeReference<List<TranscriptSegment>> SEGMENT_LIST =
      new TypeReference<>() {};

  private final VideoTranscriptTranslationJpaRepository translations;
  private final JsonMapper json;

  @Override
  public Optional<TranscriptTranslation> find(
      final long transcriptId, final LanguageCode targetLanguage) {
    return translations.findByTarget(transcriptId, targetLanguage.value()).map(this::toDomain);
  }

  @Override
  public List<String> targetsOf(final long transcriptId) {
    return translations.findTargets(transcriptId);
  }

  @Override
  public Optional<TranscriptTranslation> createIfAbsent(final TranscriptTranslation translation) {
    return translations
        .insertIfAbsent(
            translation.transcriptId(),
            translation.targetLanguage().value(),
            translation.engine().name(),
            json.writeValueAsString(translation.segments()),
            translation.createdAt(),
            translation.contributedByLearnerId())
        .map(
            id ->
                new TranscriptTranslation(
                    id,
                    translation.transcriptId(),
                    translation.targetLanguage(),
                    translation.engine(),
                    translation.segments(),
                    translation.createdAt(),
                    translation.contributedByLearnerId()));
  }

  private TranscriptTranslation toDomain(final VideoTranscriptTranslationEntity row) {
    final String segments =
        translations
            .findSegments(row.getId())
            .orElseThrow(() -> new IllegalStateException("Translation row vanished mid-read"));
    return new TranscriptTranslation(
        row.getId(),
        row.getTranscriptId(),
        new LanguageCode(row.getTargetLanguage()),
        row.getEngine(),
        json.readValue(segments, SEGMENT_LIST),
        row.getCreatedAt(),
        row.getContributedByLearnerId());
  }
}
