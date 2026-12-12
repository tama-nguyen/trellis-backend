package io.trellis.learningcontent.application.video.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.application.video.usecase.identifying.UpdateVideoLearnerSettingsCommand;
import io.trellis.learningcontent.domain.video.model.VideoLearner;
import java.time.DateTimeException;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** Validates IANA time zone and daily SRS card limits for a video learner. */
@Component
public class UpdateVideoLearnerSettingsValidator
    implements CommandValidator<UpdateVideoLearnerSettingsCommand> {
  static final int MAX_TIME_ZONE_LENGTH = 64;
  static final String INVALID = "INVALID";
  static final String OUT_OF_RANGE = "OUT_OF_RANGE";

  @Override
  public void validate(
      final RequestContext ctx,
      final UpdateVideoLearnerSettingsCommand command,
      final Violations violations) {
    violations.check(
        isValidZoneId(command.timeZone()),
        "timeZone",
        INVALID,
        "timeZone must be a valid IANA time zone");

    final Integer dailyNew = command.dailyNewLimit();
    violations.check(
        dailyNew != null && dailyNew >= 0 && dailyNew <= VideoLearner.MAX_DAILY_NEW_LIMIT,
        "dailyNewLimit",
        OUT_OF_RANGE,
        "dailyNewLimit must be between 0 and " + VideoLearner.MAX_DAILY_NEW_LIMIT);

    final Integer dailyReview = command.dailyReviewLimit();
    violations.check(
        dailyReview != null
            && dailyReview >= 0
            && dailyReview <= VideoLearner.MAX_DAILY_REVIEW_LIMIT,
        "dailyReviewLimit",
        OUT_OF_RANGE,
        "dailyReviewLimit must be between 0 and " + VideoLearner.MAX_DAILY_REVIEW_LIMIT);
  }

  // ZoneId.of is called only to see whether it throws, so its result is not needed.
  @SuppressWarnings("ResultOfMethodCallIgnored")
  private static boolean isValidZoneId(final String value) {
    if (value == null || value.isBlank() || value.length() > MAX_TIME_ZONE_LENGTH) {
      return false;
    }
    try {
      ZoneId.of(value);
      return true;
    } catch (DateTimeException invalid) {
      return false;
    }
  }
}
