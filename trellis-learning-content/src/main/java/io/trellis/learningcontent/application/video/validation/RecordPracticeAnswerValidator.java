package io.trellis.learningcontent.application.video.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.application.video.support.PracticeLearners;
import io.trellis.learningcontent.application.video.usecase.practicing.RecordPracticeAnswerCommand;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Rules of an answered exercise. The endpoint is anonymous until sign-in exists, so sizes are
 * bounded and only a real answer (at least one non-blank entry) is accepted: an exercise the
 * learner skipped or only revealed is not recorded.
 */
@Component
@RequiredArgsConstructor
public class RecordPracticeAnswerValidator
    implements CommandValidator<RecordPracticeAnswerCommand> {
  static final int MAX_ANSWERS = 20;
  static final int MAX_ANSWER_LENGTH = 1_000;
  static final int MAX_COUNT = 100;
  static final int MAX_SCORE = 100;
  static final String REQUIRED = "REQUIRED";
  static final String INVALID = "INVALID";
  static final String UNSUPPORTED = "UNSUPPORTED";
  static final String TOO_LONG = "TOO_LONG";
  static final String TOO_MANY = "TOO_MANY";
  static final String OUT_OF_RANGE = "OUT_OF_RANGE";
  static final String UNANSWERED = "UNANSWERED";

  private final PracticeLearners learners;

  @Override
  public void validate(
      final RequestContext ctx,
      final RecordPracticeAnswerCommand command,
      final Violations violations) {
    if (learners.userIdOf(ctx, command.userId()).isEmpty()) {
      violations.check(
          isUuid(command.learnerKey()),
          "learnerKey",
          REQUIRED,
          "learnerKey is required without a user");
    }
    violations.check(
        YoutubeVideoId.isValid(command.videoId()), "videoId", INVALID, "videoId is invalid");
    violations.check(
        LanguageCode.isSupported(command.language()),
        "language",
        UNSUPPORTED,
        "language is not a supported language tag");
    violations.check(command.kind() != null, "kind", REQUIRED, "kind is required");
    validateSegment(command, violations);
    validateAnswers(command, violations);
    validateCounts(command, violations);
  }

  private static void validateSegment(
      final RecordPracticeAnswerCommand command, final Violations violations) {
    final Long start = command.segmentStartMs();
    final Long end = command.segmentEndMs();
    violations.check(
        start != null
            && end != null
            && start >= 0
            && end > start
            && end <= RecordTranscriptResultValidator.MAX_TIMELINE_MS,
        "segmentStartMs",
        OUT_OF_RANGE,
        "the segment must be a non-empty range on the video timeline");
    final String sentence = command.sentence();
    violations.check(
        sentence != null && !sentence.isBlank(), "sentence", REQUIRED, "sentence is required");
    violations.check(
        sentence == null || sentence.length() <= RecordTranscriptResultValidator.MAX_SEGMENT_TEXT,
        "sentence",
        TOO_LONG,
        "sentence is too long");
  }

  private static void validateAnswers(
      final RecordPracticeAnswerCommand command, final Violations violations) {
    violations.check(
        command.answers().size() <= MAX_ANSWERS, "answers", TOO_MANY, "too many answers");
    violations.check(
        command.answers().stream().allMatch(a -> a != null && a.length() <= MAX_ANSWER_LENGTH),
        "answers",
        TOO_LONG,
        "an answer is too long");
    violations.check(
        command.answers().stream().anyMatch(a -> a != null && !a.isBlank()),
        "answers",
        UNANSWERED,
        "only answered exercises are recorded");
  }

  private static void validateCounts(
      final RecordPracticeAnswerCommand command, final Violations violations) {
    final Integer correct = command.correctCount();
    final Integer total = command.totalCount();
    violations.check(
        correct != null && total != null && correct >= 0 && correct <= total && total <= MAX_COUNT,
        "correctCount",
        OUT_OF_RANGE,
        "correctCount must be between 0 and totalCount");
    final Integer score = command.score();
    violations.check(
        score != null && score >= 0 && score <= MAX_SCORE,
        "score",
        OUT_OF_RANGE,
        "score must be between 0 and 100");
  }

  private static boolean isUuid(final String value) {
    if (value == null) {
      return false;
    }
    try {
      UUID.fromString(value);
      return true;
    } catch (IllegalArgumentException malformed) {
      return false;
    }
  }
}
