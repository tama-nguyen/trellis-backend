package io.trellis.learningcontent.application.video.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.application.video.usecase.recording.RecordTranslationResultCommand;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import org.springframework.stereotype.Component;

/**
 * Rules of the worker's translation answer: what it stores is served to every learner of the video,
 * so it gets the same bounds as a transcript result. The timeline check needs the transcript and is
 * the use case's.
 */
@Component
public class RecordTranslationResultValidator
    implements CommandValidator<RecordTranslationResultCommand> {
  static final String FIELD_OUTCOME = "outcome";
  static final String FIELD_FAILURE_CODE = "failureCode";
  static final String FIELD_SEGMENTS = "segments";
  static final String REQUIRED = "REQUIRED";
  static final String NOT_ALLOWED = "NOT_ALLOWED";
  static final String TOO_MANY = "TOO_MANY";
  static final String TOO_LONG = "TOO_LONG";

  @Override
  public void validate(
      final RequestContext ctx,
      final RecordTranslationResultCommand command,
      final Violations violations) {
    violations.check(command.outcome() != null, FIELD_OUTCOME, REQUIRED, "outcome is required");
    if (command.outcome() == TranscriptOutcome.FAILED) {
      violations.check(
          command.failureCode() != null,
          FIELD_FAILURE_CODE,
          REQUIRED,
          "failureCode is required for a failed translation");
      violations.check(
          command.segments().isEmpty(),
          FIELD_SEGMENTS,
          NOT_ALLOWED,
          "a failed translation has no segments");
      return;
    }
    violations.check(
        command.failureCode() == null,
        FIELD_FAILURE_CODE,
        NOT_ALLOWED,
        "failureCode is only for a failed translation");
    violations.check(
        !command.segments().isEmpty(), FIELD_SEGMENTS, REQUIRED, "segments must not be empty");
    violations.check(
        command.segments().size() <= RecordTranscriptResultValidator.MAX_SEGMENTS,
        FIELD_SEGMENTS,
        TOO_MANY,
        "too many segments");
    long total = 0;
    boolean segmentTooLong = false;
    for (final TranscriptSegment segment : command.segments()) {
      final int length = segment.text() == null ? 0 : segment.text().length();
      segmentTooLong |= length > RecordTranscriptResultValidator.MAX_SEGMENT_TEXT;
      total += length;
    }
    violations.check(!segmentTooLong, FIELD_SEGMENTS, TOO_LONG, "a segment's text is too long");
    violations.check(
        total <= RecordTranscriptResultValidator.MAX_TOTAL_TEXT,
        FIELD_SEGMENTS,
        TOO_LONG,
        "the translation is too long");
  }
}
