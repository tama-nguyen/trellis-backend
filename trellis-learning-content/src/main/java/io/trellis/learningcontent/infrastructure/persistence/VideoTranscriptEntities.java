package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.CaptionTrack;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import io.trellis.learningcontent.domain.video.value.VideoMetadata;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import io.trellis.learningcontent.infrastructure.persistence.entity.VideoSourceEntity;
import io.trellis.learningcontent.infrastructure.persistence.entity.VideoTranscriptEntity;
import java.util.List;

/** The one place that converts between the immutable aggregate and its rows (ADR 0004). */
final class VideoTranscriptEntities {

  private VideoTranscriptEntities() {}

  static VideoTranscript toDomain(
      final VideoTranscriptEntity transcript,
      final VideoSourceEntity source,
      final List<TranscriptSegment> segments,
      final List<TranscriptSegment> translation) {
    return new VideoTranscript(
        transcript.getId(),
        transcript.getVideoSourceId(),
        new YoutubeVideoId(source.getYoutubeVideoId()),
        new LanguageCode(transcript.getRequestedLanguage()),
        transcript.getTranslateTo() == null ? null : new LanguageCode(transcript.getTranslateTo()),
        transcript.getStatus(),
        transcript.getFailureCode(),
        metadata(source),
        transcript.getTrackKind() == null
            ? null
            : new CaptionTrack(transcript.getTrackKind(), transcript.getSourceLanguage()),
        segments,
        translation,
        transcript.getRequestedAt(),
        transcript.getCompletedAt(),
        transcript.getVersion());
  }

  private static VideoMetadata metadata(final VideoSourceEntity source) {
    return source.getTitle() == null && source.getChannelName() == null
        ? null
        : new VideoMetadata(source.getTitle(), source.getChannelName());
  }
}
