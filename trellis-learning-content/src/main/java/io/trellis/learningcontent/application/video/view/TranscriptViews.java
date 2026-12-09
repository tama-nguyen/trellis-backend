package io.trellis.learningcontent.application.video.view;

import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import java.util.List;

/** Maps the transcript aggregate to its REST representation. */
public final class TranscriptViews {
  private TranscriptViews() {}

  public static TranscriptView view(final VideoTranscript transcript) {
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
        transcript.completedAt());
  }

  private static List<TranscriptView.Segment> segments(final List<TranscriptSegment> source) {
    return source.stream()
        .map(s -> new TranscriptView.Segment(s.startMs(), s.endMs(), s.text()))
        .toList();
  }
}
