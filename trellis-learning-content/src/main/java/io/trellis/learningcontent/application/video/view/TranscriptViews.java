package io.trellis.learningcontent.application.video.view;

import io.trellis.learningcontent.domain.video.model.TranscriptTranslation;
import io.trellis.learningcontent.domain.video.model.TranslationRequest;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import java.util.List;

/** Maps the transcript aggregate and its translations to their REST representations. */
public final class TranscriptViews {
  private TranscriptViews() {}

  public static TranscriptView view(final VideoTranscript transcript) {
    return view(transcript, List.of());
  }

  public static TranscriptView view(
      final VideoTranscript transcript, final List<String> availableTranslations) {
    return new TranscriptView(
        String.valueOf(transcript.id()),
        transcript.status(),
        transcript.failureCode(),
        transcript.videoId().value(),
        transcript.language().value(),
        transcript.translateTo() == null ? null : transcript.translateTo().value(),
        transcript.video() == null
            ? null
            : new TranscriptView.VideoInfo(
                transcript.video().title(), transcript.video().channelName()),
        transcript.track() == null
            ? null
            : new TranscriptView.Track(
                transcript.track().kind(), transcript.track().sourceLanguage()),
        segments(transcript.segments()),
        segments(transcript.translation()),
        transcript.requestedAt(),
        transcript.completedAt(),
        List.copyOf(availableTranslations));
  }

  public static TranslationView view(final TranscriptTranslation translation) {
    return new TranslationView(
        String.valueOf(translation.transcriptId()),
        translation.targetLanguage().value(),
        translation.engine(),
        segments(translation.segments()),
        translation.createdAt());
  }

  private static List<TranscriptView.Segment> segments(final List<TranscriptSegment> source) {
    return source.stream()
        .map(s -> new TranscriptView.Segment(s.startMs(), s.endMs(), s.text()))
        .toList();
  }

  public static TranslationRequestView view(final TranslationRequest request) {
    return new TranslationRequestView(
        String.valueOf(request.transcriptId()),
        request.targetLanguage().value(),
        request.status(),
        request.failureCode());
  }
}
