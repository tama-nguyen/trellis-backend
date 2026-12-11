package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.application.video.port.VideoTranscriptRepository;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import io.trellis.learningcontent.infrastructure.persistence.VideoTranscriptJpaRepository.Documents;
import io.trellis.learningcontent.infrastructure.persistence.entity.VideoSourceEntity;
import io.trellis.learningcontent.infrastructure.persistence.entity.VideoTranscriptEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Implements the module's port over {@code video_transcript} and {@code video_source}. Creation is
 * a native {@code ON CONFLICT} statement because the unique key has to pick the winner of
 * concurrent first requests; every write is guarded by the version the caller read.
 */
@Repository
@RequiredArgsConstructor
class JpaVideoTranscriptRepository implements VideoTranscriptRepository {
  private static final TypeReference<List<TranscriptSegment>> SEGMENT_LIST =
      new TypeReference<>() {};

  private final VideoTranscriptJpaRepository transcripts;
  private final VideoSourceJpaRepository sources;
  private final JsonMapper json;

  @Override
  public Optional<VideoTranscript> findById(final long id) {
    return transcripts.findById(id).map(this::toDomain);
  }

  @Override
  public Optional<VideoTranscript> findByRequest(
      final YoutubeVideoId videoId, final LanguageCode language, final LanguageCode translateTo) {
    return sources
        .findByYoutubeVideoId(videoId.value())
        .flatMap(
            source ->
                transcripts.findByRequest(
                    source.getId(),
                    language.value(),
                    translateTo == null ? null : translateTo.value()))
        .map(this::toDomain);
  }

  @Override
  public Optional<VideoTranscript> createIfAbsent(final VideoTranscript.Draft draft) {
    final long sourceId = sources.upsertAndGetId(draft.videoId().value(), draft.requestedAt());
    return transcripts
        .insertIfAbsent(
            sourceId,
            draft.language().value(),
            draft.translateTo() == null ? null : draft.translateTo().value(),
            draft.requestedAt())
        .flatMap(transcripts::findById)
        .map(this::toDomain);
  }

  @Override
  public boolean updateIfVersionMatches(final VideoTranscript next) {
    final int rows =
        transcripts.updateIfVersionMatches(
            next.id(),
            next.status().name(),
            next.failureCode() == null ? null : next.failureCode().name(),
            next.track() == null ? null : next.track().kind().name(),
            next.track() == null ? null : next.track().sourceLanguage(),
            json.writeValueAsString(next.segments()),
            json.writeValueAsString(next.translation()),
            next.requestedAt(),
            next.completedAt(),
            next.version(),
            next.version() - 1);
    if (rows == 0) {
      return false;
    }
    if (next.video() != null) {
      final Instant now = next.completedAt() == null ? next.requestedAt() : next.completedAt();
      sources.updateMetadata(
          next.videoSourceId(), next.video().title(), next.video().channelName(), now);
    }
    return true;
  }

  private VideoTranscript toDomain(final VideoTranscriptEntity transcript) {
    final VideoSourceEntity source =
        sources
            .findById(transcript.getVideoSourceId())
            .orElseThrow(() -> new IllegalStateException("Transcript without a video source"));
    final Documents documents =
        transcripts
            .findDocuments(transcript.getId())
            .orElseThrow(() -> new IllegalStateException("Transcript row vanished mid-read"));
    return VideoTranscriptEntities.toDomain(
        transcript,
        source,
        json.readValue(documents.getSegments(), SEGMENT_LIST),
        json.readValue(documents.getTranslation(), SEGMENT_LIST));
  }
}
