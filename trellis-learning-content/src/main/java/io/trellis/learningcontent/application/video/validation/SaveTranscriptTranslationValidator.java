package io.trellis.learningcontent.application.video.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.application.video.usecase.translating.SaveTranscriptTranslationCommand;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.TranscriptSegment;
import org.springframework.stereotype.Component;

/**
 * Shape and size of a translation upload. The endpoint is anonymous until sign-in exists, and what
 * it stores is served to every learner of the video, so the same bounds as a worker result apply.
 * Whether the segments match the transcript's timeline needs the transcript and is checked by the
 * use case.
 */
@Component
public class SaveTranscriptTranslationValidator
    implements CommandValidator<SaveTranscriptTranslationCommand> {
  static final String FIELD_TARGET = "targetLanguage";
  static final String FIELD_ENGINE = "engine";
  static final String FIELD_SEGMENTS = "segments";
  static final String UNSUPPORTED = "UNSUPPORTED";
  static final String REQUIRED = "REQUIRED";
  static final String TOO_MANY = "TOO_MANY";
  static final String TOO_LONG = "TOO_LONG";

  @Override
  public void validate(
      final RequestContext ctx,
      final SaveTranscriptTranslationCommand command,
      final Violations violations) {
    violations.check(
        LanguageCode.isSupported(command.targetLanguage()),
        FIELD_TARGET,
        UNSUPPORTED,
        "targetLanguage is not a supported language tag");
    violations.check(command.engine() != null, FIELD_ENGINE, REQUIRED, "engine is required");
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
