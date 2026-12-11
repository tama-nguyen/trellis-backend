package io.trellis.learningcontent.application.video.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.application.video.usecase.recording.RecordTranscriptResultCommand;
import io.trellis.learningcontent.domain.video.value.CaptionTrack;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import io.trellis.learningcontent.domain.video.value.VideoMetadata;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Rules of a worker result. The worker is trusted, but its payload is stored verbatim as JSONB and
 * served to every browser, so size and shape are bounded here rather than trusted. Every list is
 * checked in full but reported only up to {@link #MAX_REPORTED} violations, so a hostile body
 * cannot turn the error response into an amplifier.
 */
@Component
public class RecordTranscriptResultValidator
    implements CommandValidator<RecordTranscriptResultCommand> {
  public static final int MAX_SEGMENTS = 10_000;
  public static final int MAX_SEGMENT_TEXT = 1_000;
  public static final long MAX_TOTAL_TEXT = 1_000_000;
  public static final long MAX_TIMELINE_MS = 24L * 60 * 60 * 1000;
  public static final int MAX_TITLE = 500;
  public static final int MAX_CHANNEL = 300;
  static final int MAX_REPORTED = 20;
  static final int MAX_LANGUAGE_TAG = 35;
  static final Pattern LANGUAGE_TAG = Pattern.compile("^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*$");

  static final String FIELD_OUTCOME = "outcome";
  static final String FIELD_FAILURE_CODE = "failureCode";
  static final String FIELD_TRACK = "track";
  static final String FIELD_VIDEO = "video";
  static final String FIELD_SEGMENTS = "segments";
  static final String FIELD_TRANSLATION = "translation";
  static final String REQUIRED = "REQUIRED";
  static final String NOT_ALLOWED = "NOT_ALLOWED";
  static final String INVALID = "INVALID";
  static final String TOO_LONG = "TOO_LONG";
  static final String TOO_MANY = "TOO_MANY";
  static final String OUT_OF_ORDER = "OUT_OF_ORDER";

  @Override
  public void validate(
      final RequestContext ctx,
      final RecordTranscriptResultCommand command,
      final Violations violations) {
    if (command.outcome() == null) {
      violations.add(FIELD_OUTCOME, REQUIRED, "outcome is required");
      return;
    }
    validateVideo(command.video(), violations);
    if (command.outcome() == TranscriptOutcome.READY) {
      validateReady(command, violations);
    } else {
      validateFailed(command, violations);
    }
  }

  private static void validateReady(
      final RecordTranscriptResultCommand command, final Violations violations) {
    violations.check(
        command.failureCode() == null,
        FIELD_FAILURE_CODE,
        NOT_ALLOWED,
        "failureCode is only for a FAILED outcome");
    validateTrack(command.track(), violations);
    violations.check(
        !command.segments().isEmpty(), FIELD_SEGMENTS, REQUIRED, "segments must not be empty");
    validateSegments(FIELD_SEGMENTS, command.segments(), violations);
    validateSegments(FIELD_TRANSLATION, command.translation(), violations);
  }

  private static void validateFailed(
      final RecordTranscriptResultCommand command, final Violations violations) {
    violations.check(
        command.failureCode() != null,
        FIELD_FAILURE_CODE,
        REQUIRED,
        "failureCode is required for a FAILED outcome");
    violations.check(
        command.track() == null, FIELD_TRACK, NOT_ALLOWED, "track is only for a READY outcome");
    violations.check(
        command.segments().isEmpty() && command.translation().isEmpty(),
        FIELD_SEGMENTS,
        NOT_ALLOWED,
        "segments and translation are only for a READY outcome");
  }

  private static void validateVideo(final VideoMetadata video, final Violations violations) {
    if (video == null) {
      return;
    }
    violations.check(
        video.title() == null || video.title().length() <= MAX_TITLE,
        FIELD_VIDEO,
        TOO_LONG,
        "video.title must be at most " + MAX_TITLE + " characters");
    violations.check(
        video.channelName() == null || video.channelName().length() <= MAX_CHANNEL,
        FIELD_VIDEO,
        TOO_LONG,
        "video.channelName must be at most " + MAX_CHANNEL + " characters");
  }

  private static void validateTrack(final CaptionTrack track, final Violations violations) {
    if (track == null || track.kind() == null || track.sourceLanguage() == null) {
      violations.add(FIELD_TRACK, REQUIRED, "track with kind and sourceLanguage is required");
      return;
    }
    violations.check(
        track.sourceLanguage().length() <= MAX_LANGUAGE_TAG
            && LANGUAGE_TAG.matcher(track.sourceLanguage()).matches(),
        FIELD_TRACK,
        INVALID,
        "track.sourceLanguage must be a language tag");
  }

  private static void validateSegments(
      final String field, final List<TranscriptSegment> segments, final Violations violations) {
    if (segments.size() > MAX_SEGMENTS) {
      violations.add(field, TOO_MANY, field + " must have at most " + MAX_SEGMENTS + " items");
      return;
    }
    long totalText = 0;
    long previousStart = 0;
    for (int index = 0; index < segments.size(); index++) {
      final TranscriptSegment segment = segments.get(index);
      final String at = field + "[" + index + "]";
      totalText += segment.text() == null ? 0 : segment.text().length();
      if (violations.asList().size() >= MAX_REPORTED) {
        continue;
      }
      violations.check(
          segment.text() != null
              && !segment.text().isBlank()
              && segment.text().length() <= MAX_SEGMENT_TEXT,
          at + ".text",
          INVALID,
          "text must be 1 to " + MAX_SEGMENT_TEXT + " characters");
      violations.check(
          segment.startMs() >= 0
              && segment.endMs() > segment.startMs()
              && segment.endMs() <= MAX_TIMELINE_MS,
          at,
          INVALID,
          "startMs and endMs must satisfy 0 <= startMs < endMs <= " + MAX_TIMELINE_MS);
      violations.check(
          segment.startMs() >= previousStart,
          at,
          OUT_OF_ORDER,
          "segments must be ordered by startMs");
      previousStart = segment.startMs();
    }
    violations.check(
        totalText <= MAX_TOTAL_TEXT,
        field,
        TOO_LONG,
        field + " must hold at most " + MAX_TOTAL_TEXT + " characters of text in total");
  }
}
