package io.trellis.learningcontent.domain.video.model;

import io.trellis.common.error.ConflictException;
import io.trellis.learningcontent.api.dto.TranscriptFailureCode;
import io.trellis.learningcontent.api.dto.TranscriptStatus;
import io.trellis.learningcontent.api.error.VideoErrorCode;
import io.trellis.learningcontent.domain.video.value.CaptionTrack;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import io.trellis.learningcontent.domain.video.value.VideoMetadata;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The transcript of one video in one language, optionally with a translation. Shared by every
 * learner: the key is (video, language, translateTo), so a second request for the same key finds
 * this one instead of asking the worker again.
 *
 * <p>Immutable: each transition returns the next state with {@code version + 1}, and the repository
 * writes it only if the stored version is still the one that was read. {@code PENDING} leaves only
 * through {@link #complete} or {@link #fail}; a transient failure may return to {@code PENDING}
 * through {@link #retry}.
 *
 * @param videoSourceId row of the video this transcript belongs to
 * @param video null until the worker has reported it
 * @param track null until the transcript is ready
 * @param completedAt null while pending
 * @param version starts at 1, increases by one per change
 */
public record VideoTranscript(
    Long id,
    Long videoSourceId,
    YoutubeVideoId videoId,
    LanguageCode language,
    LanguageCode translateTo,
    TranscriptStatus status,
    TranscriptFailureCode failureCode,
    VideoMetadata video,
    CaptionTrack track,
    List<TranscriptSegment> segments,
    List<TranscriptSegment> translation,
    Instant requestedAt,
    Instant completedAt,
    long version) {
  public static final String AGGREGATE_TYPE = "VideoTranscript";
  private static final long FIRST_VERSION = 1;

  /** Failures that say something about the upstream right now, not about the video. */
  private static final Set<TranscriptFailureCode> TRANSIENT_FAILURES =
      Set.of(TranscriptFailureCode.UPSTREAM_BLOCKED, TranscriptFailureCode.UPSTREAM_ERROR);

  public VideoTranscript {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(videoSourceId, "videoSourceId");
    Objects.requireNonNull(videoId, "videoId");
    Objects.requireNonNull(language, "language");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(requestedAt, "requestedAt");
    segments = List.copyOf(segments);
    translation = List.copyOf(translation);
  }

  public static Draft draft(
      final YoutubeVideoId videoId,
      final LanguageCode language,
      final LanguageCode translateTo,
      final Instant requestedAt) {
    return new Draft(videoId, language, translateTo, requestedAt);
  }

  /** A request that has no row yet; it becomes a {@code PENDING} transcript when saved. */
  public record Draft(
      YoutubeVideoId videoId,
      LanguageCode language,
      LanguageCode translateTo,
      Instant requestedAt) {
    public Draft {
      Objects.requireNonNull(videoId, "videoId");
      Objects.requireNonNull(language, "language");
      Objects.requireNonNull(requestedAt, "requestedAt");
    }

    public long version() {
      return FIRST_VERSION;
    }
  }

  public boolean isPending() {
    return status == TranscriptStatus.PENDING;
  }

  public boolean isReady() {
    return status == TranscriptStatus.READY;
  }

  /**
   * Whether {@code other} has exactly this transcript's timeline: as many segments, each with the
   * same start and end. A translation must, or its lines would not pair with the sentences.
   */
  public boolean hasTimelineOf(final List<TranscriptSegment> other) {
    if (other.size() != segments.size()) {
      return false;
    }
    for (int index = 0; index < segments.size(); index++) {
      final TranscriptSegment mine = segments.get(index);
      final TranscriptSegment theirs = other.get(index);
      if (mine.startMs() != theirs.startMs() || mine.endMs() != theirs.endMs()) {
        return false;
      }
    }
    return true;
  }

  /**
   * True for a transient failure that has been failed for at least {@code delay}: asking again may
   * now succeed, so the next request should queue a new attempt instead of replaying the failure.
   */
  public boolean canRetry(final Instant now, final Duration delay) {
    return status == TranscriptStatus.FAILED
        && TRANSIENT_FAILURES.contains(failureCode)
        && !completedAt.plus(delay).isAfter(now);
  }

  /** True when the last attempt failed because YouTube refused the worker's address. */
  public boolean isUpstreamBlocked() {
    return status == TranscriptStatus.FAILED
        && failureCode == TranscriptFailureCode.UPSTREAM_BLOCKED;
  }

  /**
   * True for a pending transcript whose request is older than {@code timeout}: its event was lost
   * or dead-lettered without a result, so the next request should queue a fresh attempt.
   */
  public boolean isStalePending(final Instant now, final Duration timeout) {
    return isPending() && !requestedAt.plus(timeout).isAfter(now);
  }

  /**
   * Starts a new attempt from a retryable failure or a stale pending request. A pending row stays
   * pending, so a late result of the earlier attempt still lands.
   */
  public VideoTranscript retry(final Instant now) {
    require(
        status == TranscriptStatus.FAILED || isPending(),
        "Only a failed or pending transcript can be requested again");
    return new VideoTranscript(
        id,
        videoSourceId,
        videoId,
        language,
        translateTo,
        TranscriptStatus.PENDING,
        null,
        video,
        null,
        List.of(),
        List.of(),
        now,
        null,
        version + 1);
  }

  public VideoTranscript complete(
      final VideoMetadata reportedVideo,
      final CaptionTrack reportedTrack,
      final List<TranscriptSegment> reportedSegments,
      final List<TranscriptSegment> reportedTranslation,
      final Instant now) {
    require(isPending(), "Only a pending transcript can be completed");
    // READY with an empty translation is valid: YouTube offers few translation targets and
    // rate-limits
    // that endpoint long before plain caption fetches, so the worker reports the source captions
    // and
    // leaves the translation empty (trellis-ai docs/evidence/TL-7-transcript-spike.md on branch
    // feat/TL-7-video-transcript-worker). Rejecting it would leave the transcript PENDING forever.
    return new VideoTranscript(
        id,
        videoSourceId,
        videoId,
        language,
        translateTo,
        TranscriptStatus.READY,
        null,
        reportedVideo,
        reportedTrack,
        reportedSegments,
        reportedTranslation,
        requestedAt,
        now,
        version + 1);
  }

  public VideoTranscript fail(
      final TranscriptFailureCode code, final VideoMetadata reportedVideo, final Instant now) {
    require(isPending(), "Only a pending transcript can fail");
    Objects.requireNonNull(code, "code");
    return new VideoTranscript(
        id,
        videoSourceId,
        videoId,
        language,
        translateTo,
        TranscriptStatus.FAILED,
        code,
        reportedVideo == null ? video : reportedVideo,
        null,
        List.of(),
        List.of(),
        requestedAt,
        now,
        version + 1);
  }

  private static void require(final boolean allowed, final String message) {
    if (!allowed) {
      throw new ConflictException(VideoErrorCode.VIDEO_TRANSCRIPT_INVALID_TRANSITION, message);
    }
  }
}
