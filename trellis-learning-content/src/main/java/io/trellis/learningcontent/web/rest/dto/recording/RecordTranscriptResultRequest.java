package io.trellis.learningcontent.web.rest.dto.recording;

import io.trellis.learningcontent.api.dto.CaptionTrackKind;
import io.trellis.learningcontent.api.dto.TranscriptFailureCode;
import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.application.video.usecase.recording.RecordTranscriptResultCommand;
import io.trellis.learningcontent.domain.video.value.CaptionTrack;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import io.trellis.learningcontent.domain.video.value.VideoMetadata;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Body of the worker's result. Bean Validation checks shape only; which fields an outcome needs,
 * and every size limit, belong to {@code RecordTranscriptResultValidator}.
 */
public record RecordTranscriptResultRequest(
    @NotNull TranscriptOutcome outcome,
    TranscriptFailureCode failureCode,
    @Valid VideoInfoRequest video,
    @Valid TrackRequest track,
    List<@Valid @NotNull SegmentRequest> segments,
    List<@Valid @NotNull SegmentRequest> translation) {

  public RecordTranscriptResultCommand toCommand() {
    return new RecordTranscriptResultCommand(
        outcome,
        failureCode,
        video == null ? null : new VideoMetadata(video.title(), video.channelName()),
        track == null ? null : new CaptionTrack(track.kind(), track.sourceLanguage()),
        segments(segments),
        segments(translation));
  }

  private static List<TranscriptSegment> segments(final List<SegmentRequest> source) {
    return source == null
        ? List.of()
        : source.stream()
            .map(s -> new TranscriptSegment(s.startMs(), s.endMs(), s.text()))
            .toList();
  }

  public record VideoInfoRequest(String title, String channelName) {}

  public record TrackRequest(@NotNull CaptionTrackKind kind, @NotNull String sourceLanguage) {}

  public record SegmentRequest(@NotNull Long startMs, @NotNull Long endMs, @NotNull String text) {}
}
