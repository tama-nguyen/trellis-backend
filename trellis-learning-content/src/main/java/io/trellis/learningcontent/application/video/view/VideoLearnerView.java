package io.trellis.learningcontent.application.video.view;

import io.trellis.learningcontent.domain.video.model.VideoLearner;
import jakarta.validation.constraints.NotNull;

/** Profile and spaced-repetition settings of the signed-in video learner. */
public record VideoLearnerView(
    @NotNull String learnerId,
    @NotNull String timeZone,
    @NotNull int dailyNewLimit,
    @NotNull int dailyReviewLimit) {

  public static VideoLearnerView of(final VideoLearner learner) {
    return new VideoLearnerView(
        String.valueOf(learner.id()),
        learner.timeZone(),
        learner.dailyNewLimit(),
        learner.dailyReviewLimit());
  }
}
